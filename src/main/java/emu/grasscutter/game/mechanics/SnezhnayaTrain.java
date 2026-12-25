package emu.grasscutter.game.mechanics;

import emu.grasscutter.Loggers;
import emu.grasscutter.data.GameData;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.entity.EntitySnezhnayaTrain;
import emu.grasscutter.game.entity.EntitySnezhnayaTrain.CallingStop;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.entity.create_config.CreateGadgetEntityConfig;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.EnterReason;
import emu.grasscutter.game.world.Scene;
import emu.grasscutter.server.event.player.PlayerTeleportEvent.TeleportType;
import emu.grasscutter.server.packet.send.movement.PacketEntityStartCurveMoveNotify;
import emu.grasscutter.server.packet.send.movement.PacketSnezhnayaTrainLocationNotify;
import emu.grasscutter.utils.JsonUtils;
import emu.grasscutter.utils.Position;
import lombok.Data;
import lombok.val;
import org.anime_game_servers.multi_proto.gi.messages.battle.event.EvtSyncTransform;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.CurvePath;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.CurveRouteInfo;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.train.SnezhnayaTrainState;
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
 * TODO: the depots it goes back to, and the passing trains
 * TODO: the client tells when the player gets on or off this train (cmd id 1548 in 7.0, one boolean), not handled, without a
 *  model yet. It'd tell who has to get off on a call, whether the train is empty, and who to put back on it, e.g. after a login
 *  (see PlatformRefInfo). Getting off isn't always told on a teleport, a scene change has to clear it too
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
    /** Opens the rest of Snezhnaya, else limited to the region around station 1 */
    private static final int OPEN_STATE_AQ701101 = 7058;

    /** Where players arrive inside, relative to the train, in SnezhnayaTrainOverallExcelConfigData */
    private static final Position TELEPORT_OFFSET = new Position(0f, 2.8f, -10.6f);

    /** In seconds, "interval" in SnezhnayaTrainOverallExcelConfigData */
    private static final int LOCATION_INTERVAL = 2;

    /** The points of the tracks' curves, by curve group id */
    private static final Map<Integer, List<Position>> curvePoints = new ConcurrentHashMap<>();
    /** The station of the curves with a platform, by curve group id: one curve to stop there, another to pass it */
    private static final Map<Integer, Integer> curveStations = new ConcurrentHashMap<>();

    /**
     * NOTE: SnezhnayaTrainCurveMapping.json is generated, not a file of the game: the points come from
     *  BinOutput/LevelDesign/SceneCurves, the station ids from SnezhnayaTrainStationMapConfigData. To generate again for a
     *  version with new stations
     */
    static void loadCurvePoints() {
        curvePoints.clear();
        curveStations.clear();
        try {
            JsonUtils.loadToList(getResourcePath("Server/SnezhnayaTrainCurveMapping.json"), CurveMapping.class).stream()
                .filter(entry -> entry.getSceneId() == SCENE_ID)
                .forEach(entry -> {
                    curvePoints.put(entry.getCurveGroupId(), entry.getPoints());
                    if (entry.getStationId() != 0) curveStations.put(entry.getCurveGroupId(), entry.getStationId());
                });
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
                train.clearTrip();
                scene.broadcastPacket(new PacketEntityStartCurveMoveNotify(train, route));
            } else {
                train = new EntitySnezhnayaTrain(scene, new CreateGadgetEntityConfig(GADGET_ID)
                    .setBornPos(start.position())
                    .setBornRot(start.rotation()));
                train.setCurveRouteInfo(route);
                scene.addSnezhnayaTrain(PLAYER_TRAIN_ID, train);
            }
            // NONE first, else the modifier isn't added again if the value is already STOP, e.g. on a second call
            train.sgvChangeCallingStop(CallingStop.NONE);
            train.sgvChangeCallingStop(CallingStop.STOP);
            broadcastLocation(train);
        }
        return true;
    }

    /**
     * Starts a trip, or changes the running one. The client plans it: the stations in order, and all the curves to follow.
     * TODO: officially refused while something else is on the track
     * @param stations From the station left, or the last one passed, to the target
     * @return False if there's no train, or the curves don't start where it is
     */
    public static boolean setDestination(Scene scene, List<Integer> stations, List<CurvePath> paths) {
        val train = scene.getSnezhnayaTrainById(PLAYER_TRAIN_ID);
        if (train == null || stations.size() < 2) {
            logger.warn("The Snezhnaya train can't go to the stations {}, train: {}", stations, train);
            return false;
        }
        synchronized (scene) {
            val current = train.getCurveRouteInfo();
            val curve = switchCurveToNewPath(paths, current.getCurveGroupId());
            if (curve == null) {
                logger.warn("The Snezhnaya train's curve {} isn't on the way to the stations {}", current.getCurveGroupId(), stations);
                return false;
            }
            val route = new CurveRouteInfo();
            route.setCurveGroupId(curve);
            route.setCurveId(current.getCurveId());
            route.setCurveProgress(current.getCurveProgress());
            route.setSpeed(current.getSpeed());
            route.setFollowPathList(paths);
            route.setStartTime(scene.getSceneTime());
            route.setStarted(true);
            train.setCurveRouteInfo(route);
            train.startTrip(stations);

            scene.broadcastPacket(new PacketEntityStartCurveMoveNotify(train, route));
            train.sgvChangeCallingStop(CallingStop.NONE);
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
        if (train != null) player.sendPacket(new PacketSnezhnayaTrainLocationNotify(train));
    }

    /**
     * The client moves the train, and tells several times a second how far it is along its route. Kept to show the train there
     * later, and to go on from there on a new destination.
     */
    public static void syncRoute(Scene scene, EvtSyncTransform sync) {
        val train = scene.getSnezhnayaTrainById(PLAYER_TRAIN_ID);
        val route = sync.getCurveRouteInfo();
        if (train == null || train.getId() != sync.getEntityId() || route == null) return;
        // a late one, from before the train was started again
        if (route.getStartTime() < train.getCurveRouteInfo().getStartTime()) return;

        route.setStarted(true); // the client says false once stopped, but officially it's always sent as started
        train.setCurveRouteInfo(route);
    }

    /** The client tells when the train reaches some of the points, the last one of each curve with a station included */
    public static void onCurvePointArrival(Scene scene, GameEntity<?> entity, int curveGroupId, int point) {
        val train = scene.getSnezhnayaTrainById(PLAYER_TRAIN_ID);
        if (train == null || train != entity) return;

        val route = train.getCurveRouteInfo();
        route.setCurveGroupId(curveGroupId);
        route.setCurveId(point);
        route.setCurveProgress(0f);
        if (isRouteStopped(route)) {
            if (train.getTripState() == SnezhnayaTrainState.RUNNING) {
                train.arrive();
                train.sgvChangeCallingStop(CallingStop.STOP);
            }
            broadcastLocation(train);
        } else if (isCurveLastPoint(route) && train.passStation(curveStations.getOrDefault(curveGroupId, 0))) {
            broadcastLocation(train);
        }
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
        // Side effect: not about the train, but it would be pretty much useless with the map locked
        player.getProgressManager().setOpenStateFromServer(OPEN_STATE_AQ701101, 1);
    }

    private static void broadcastLocation(EntitySnezhnayaTrain train) {
        train.getScene().broadcastPacket(new PacketSnezhnayaTrainLocationNotify(train));
    }

    /** At the last point of the last curve to follow */
    private static boolean isRouteStopped(CurveRouteInfo route) {
        if (!isCurveLastPoint(route)) return false;
        val curves = getCurvesOfPaths(route.getFollowPathList());
        return curves.isEmpty() || curves.get(curves.size() - 1) == route.getCurveGroupId();
    }

    /** Of the curve it's on */
    private static boolean isCurveLastPoint(CurveRouteInfo route) {
        val points = curvePoints.get(route.getCurveGroupId());
        return points != null && route.getCurveId() >= points.size() - 1;
    }

    private static List<Integer> getCurvesOfPaths(List<CurvePath> paths) {
        return paths.stream().flatMap(path -> path.getCurveIdList().stream()).toList();
    }

    /**
     * The curve of the new path on which the train goes on. Usually the ongoing one, but each station has two with the same
     * points, to stop there or to pass it: the train switches to the other one if it was to stop there and now passes it.
     * @return Null if the new path doesn't go through where the train is
     */
    @Nullable
    private static Integer switchCurveToNewPath(List<CurvePath> paths, int ongoingCurve) {
        val curves = getCurvesOfPaths(paths);
        if (curves.contains(ongoingCurve)) return ongoingCurve;
        val station = curveStations.get(ongoingCurve);
        // NOTE: relies on a station having 2 curves at most (stop, pass) with the same points, may not hold in later versions
        return station == null ? null : curves.stream().filter(curve -> station.equals(curveStations.get(curve))).findFirst().orElse(null);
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
        private int stationId;
        private List<Position> points;
    }
}
