package emu.grasscutter.game.mechanics;

import emu.grasscutter.Loggers;
import emu.grasscutter.data.GameData;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.entity.create_config.CreateGadgetEntityConfig;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.EnterReason;
import emu.grasscutter.game.world.Scene;
import emu.grasscutter.server.event.player.PlayerTeleportEvent.TeleportType;
import emu.grasscutter.server.packet.send.PacketEntityStartCurveMoveNotify;
import emu.grasscutter.server.packet.send.PacketServerGlobalValueChangeNotify;
import emu.grasscutter.server.packet.send.PacketSnezhnayaTrainLocationNotify;
import emu.grasscutter.utils.JsonUtils;
import emu.grasscutter.utils.Position;
import lombok.Data;
import lombok.val;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.CurveRouteInfo;
import org.anime_game_servers.multi_proto.gi.messages.scene.entity.PlatformRefInfo;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static emu.grasscutter.utils.FileUtils.getResourcePath;

/**
 * The player's train in Snezhnaya, not from a group: created on the first call, then the same one is moved by the next calls.
 * TODO: the departures, the depots it goes back to, and the passing trains
 */
public class SnezhnayaTrain {
    private static final Logger logger = Loggers.getScriptSystem();
    private static final int SCENE_ID = 3;
    /** The furnished one. The older, unfurnished train 73144055 takes its place during the archon quest, not supported */
    private static final int GADGET_ID = 73094085;
    /** Officially not sent, i.e. 0. The others are the passing trains, see the ids in SnezhnayaTrainTrackExcelConfigData */
    private static final int PLAYER_TRAIN_ID = 0;

    /** Without it, no call train button, no icon on the map, and the control panel refuses every station */
    private static final int OPEN_STATE_SNEZHNAYA_TRAIN_UNLOCK = 7010;

    /** 0 on each start, 1 once called, 2 when standing in a depot */
    private static final String SGV_CALLING_STOP_KEY = "SGV_SnezhnayaTrain_PlayerCallingStop";

    /** Where players arrive inside, relative to the train, in SnezhnayaTrainOverallExcelConfigData */
    private static final Position TELEPORT_OFFSET = new Position(0f, 2.8f, -10.6f);

    /** In seconds, "interval" in SnezhnayaTrainOverallExcelConfigData */
    private static final int LOCATION_INTERVAL = 2;

    /** The points of the tracks' curves, by curve group id */
    private static final Map<Integer, List<Position>> curvePoints = new ConcurrentHashMap<>();

    static void loadCurvePoints() {
        curvePoints.clear();
        try {
            JsonUtils.loadToList(getResourcePath("Server/SnezhnayaTrainCurveMapping.json"), CurveMapping.class).stream()
                .filter(entry -> entry.getSceneId() == SCENE_ID)
                .forEach(entry -> curvePoints.put(entry.getCurveGroupId(), entry.getPoints()));
            logger.debug("Loaded {} Snezhnaya train curves.", curvePoints.size());
        } catch (IOException | NullPointerException e) {
            logger.error("Unable to load the Snezhnaya train curves.", e);
        }
    }

    /**
     * The train comes to the player. The client chooses where it starts from, some way before the stop, and its speed: from
     * there it's the client that moves it along the curve until the stop, and reports its position.
     * TODO: the players still on the train have to get off first, officially told by a message without a model yet
     * @return False if it's not the player's train, or it can't start from there
     */
    public static boolean callTrain(Scene scene, CurveRouteInfo route) {
        if (scene.getId() != SCENE_ID || !GameData.getGadgetDataMap().containsKey(GADGET_ID)) return false;
        if (route.getTrainId() != PLAYER_TRAIN_ID) {
            logger.warn("Call of the Snezhnaya train {} not handled, only the player's train can be called", route.getTrainId());
            return false;
        }
        val start = getStartTransform(route);
        if (start == null) {
            logger.warn("Unknown start for the Snezhnaya train: curve {} point {}", route.getCurveGroupId(), route.getCurveId());
            return false;
        }
        route.setStartTime(scene.getSceneTime());
        route.setStarted(true);

        // synchronized like the scene's own changes of its entities, else two calls at once could create two trains
        synchronized (scene) {
            var train = scene.getSnezhnayaTrainById(PLAYER_TRAIN_ID);
            if (train != null) {
                train.move(start.position(), start.rotation());
                train.setCurveRouteInfo(route);
                scene.broadcastPacket(new PacketEntityStartCurveMoveNotify(train, route));
            } else {
                train = new EntityGadget(scene, new CreateGadgetEntityConfig(GADGET_ID)
                    .setBornPos(start.position())
                    .setBornRot(start.rotation()));
                train.setCurveRouteInfo(route);
                scene.addSnezhnayaTrain(PLAYER_TRAIN_ID, train);
            }
            // both are sent officially, in this order
            sgvChangeCallingStop(train, 0f);
            sgvChangeCallingStop(train, 1f);
            broadcastLocation(train);
        }
        return true;
    }

    /** Tells the players in the scene where the train is while it moves, called every second */
    public static void onTick(Scene scene) {
        if (scene.getTickCount() % LOCATION_INTERVAL != 0) return;
        val train = scene.getSnezhnayaTrainById(PLAYER_TRAIN_ID);
        if (train != null && !isRouteStopped(train.getCurveRouteInfo())) broadcastLocation(train);
    }

    /** Tells the player where the train is, moving or not: to call once they've entered the scene */
    public static void sendLocation(Player player) {
        val train = player.getScene().getSnezhnayaTrainById(PLAYER_TRAIN_ID);
        if (train != null) player.sendPacket(new PacketSnezhnayaTrainLocationNotify(train, train.getCurveRouteInfo()));
    }

    /**
     * The client tells when the train reaches some of the points, the last one included. The route is kept up to date, so that
     * the train is shown there later, and doesn't start again from where it was called.
     */
    public static void onCurvePointArrival(Scene scene, GameEntity<?> entity, int curveGroupId, int point) {
        val train = scene.getSnezhnayaTrainById(PLAYER_TRAIN_ID);
        if (train == null || train != entity) return;

        val route = train.getCurveRouteInfo();
        route.setCurveGroupId(curveGroupId);
        route.setCurveId(point);
        route.setCurveProgress(0f);
        route.setStartTime(scene.getSceneTime());
        if (isRouteStopped(route)) broadcastLocation(train);
    }

    /**
     * Known limitation: the server doesn't keep the ability state of the entities (AbilitySyncStateInfo: modifiers, mixins,
     * override values), so it can't send it when they're shown again, e.g. after a teleport. The client then initializes the
     * train's abilities again, which creates its triggers and interior again. The new ones replace those of before, else their
     * options add up.
     * Officially it's empty only the first time the train is shown, then sent with isInited, and the triggers stay the same.
     * TODO: not needed any more once the ability state is synced
     */
    public static void removePreviousTrainGadgets(GameEntity<?> owner, int gadgetId) {
        if (!(owner instanceof EntityGadget train) || train.getGadgetId() != GADGET_ID) return;
        val scene = owner.getScene();
        val previous = scene.getEntities().values().stream()
            .filter(e -> e instanceof EntityGadget g && g.getGadgetId() == gadgetId && g.getOwnerEntityId() == owner.getId())
            .toList();
        previous.forEach(scene::killEntity);
    }

    /**
     * The player is sent to the train's own position, then the client puts it inside, moving or not (see PlatformRefInfo)
     * TODO: untested in co-op, where the scene isn't paused, but it should work correctly
     * @return False if there's no train
     */
    public static boolean teleportToTrain(Player player) {
        val scene = player.getWorld().getScenes().get(SCENE_ID);
        val train = scene != null ? scene.getSnezhnayaTrainById(PLAYER_TRAIN_ID) : null;
        if (train == null) {
            logger.warn("Player {} can't be teleported to the Snezhnaya train, there's none", player.getUid());
            return false;
        }
        val teleported = player.getWorld().transferPlayerToScene(player, SCENE_ID, TeleportType.INTERNAL,
            EnterReason.TransportToSnezhnayaTrain, null, new Position(train.getPosition()), null);
        if (teleported) player.setPlatformRefInfo(new PlatformRefInfo(train.getId(), TELEPORT_OFFSET.toProto()));
        return teleported;
    }

    /** TODO: officially switched by the archon quest, more than once */
    public static void unlock(Player player) {
        player.getProgressManager().setOpenStateFromServer(OPEN_STATE_SNEZHNAYA_TRAIN_UNLOCK, 1);
    }

    private static void broadcastLocation(EntityGadget train) {
        train.getScene().broadcastPacket(new PacketSnezhnayaTrainLocationNotify(train, train.getCurveRouteInfo()));
    }

    /** At the last point of the last curve to follow */
    private static boolean isRouteStopped(CurveRouteInfo route) {
        val points = curvePoints.get(route.getCurveGroupId());
        if (points == null || route.getCurveId() < points.size() - 1) return false;

        val curves = route.getFollowPathList().stream().flatMap(path -> path.getCurveIdList().stream()).toList();
        return curves.isEmpty() || curves.get(curves.size() - 1) == route.getCurveGroupId();
    }

    private static void sgvChangeCallingStop(EntityGadget train, float value) {
        train.getGlobalAbilityValues().put(SGV_CALLING_STOP_KEY, value);
        train.getScene().broadcastPacket(new PacketServerGlobalValueChangeNotify(train, SGV_CALLING_STOP_KEY, value));
    }

    /** In a straight line between the two points, towards the next one: only until the client reports the real position */
    @Nullable
    private static Transform getStartTransform(CurveRouteInfo route) {
        val points = curvePoints.get(route.getCurveGroupId());
        val index = route.getCurveId(); // a point of the curve in this message
        if (points == null || points.size() < 2 || index < 0 || index >= points.size()) return null;

        val isLast = index == points.size() - 1;
        val from = points.get(isLast ? index - 1 : index);
        val to = points.get(isLast ? index : index + 1);
        val progress = isLast ? 1f : Math.max(0f, Math.min(1f, route.getCurveProgress()));
        val dx = to.getX() - from.getX();
        val dy = to.getY() - from.getY();
        val dz = to.getZ() - from.getZ();
        val pitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        val yaw = Math.toDegrees(Math.atan2(dx, dz));
        return new Transform(
            new Position(from.getX() + dx * progress, from.getY() + dy * progress, from.getZ() + dz * progress),
            new Position((float) (pitch + 360) % 360, (float) (yaw + 360) % 360, 0f));
    }

    private record Transform(Position position, Position rotation) {}

    @Data
    public static class CurveMapping {
        private int sceneId;
        private int curveGroupId;
        private List<Position> points;
    }
}
