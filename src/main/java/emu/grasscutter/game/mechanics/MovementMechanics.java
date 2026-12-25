package emu.grasscutter.game.mechanics;

import emu.grasscutter.Loggers;
import emu.grasscutter.data.binout.curves.SceneCurve;
import emu.grasscutter.data.binout.curves.SceneCurves;
import emu.grasscutter.data.common.ScenePointArrayData.PointArrayPoint;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.world.Scene;
import emu.grasscutter.server.packet.send.movement.PacketArcLightStateUpdateNotify;
import emu.grasscutter.server.packet.send.movement.PacketAvatarEnterCurveNotify;
import emu.grasscutter.server.packet.send.movement.PacketAvatarFollowCurveNotify;
import emu.grasscutter.server.packet.send.movement.PacketAvatarFollowRouteNotify;
import emu.grasscutter.server.packet.send.movement.PacketEntityStartCurveMoveNotify;
import emu.grasscutter.server.packet.send.movement.PacketMaglevStateChangeNotify;
import emu.grasscutter.server.packet.send.movement.PacketMaglevStateUpdateNotify;
import emu.grasscutter.utils.JsonUtils;
import lombok.Data;
import lombok.val;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.AvatarCurveMotionType;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.CurveRouteInfo;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.MaglevStateInfo;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static emu.grasscutter.utils.FileUtils.getResourcePath;

/**
 * Special movements moving the player's avatar, usually triggered by a ServerLuaCall (e.g. SLC_ArkheCannon_Shoot).
 * Only the curve and route moves for now, other move types will follow.
 */
public class MovementMechanics {
    private static final Logger logger = Loggers.getScriptSystem();
    private static final Map<EntityKey, CurveMoveMapping> curveMoveMap = new ConcurrentHashMap<>();
    private static final Map<EntityKey, RouteMove> routeMoveMap = new ConcurrentHashMap<>();
    /** For the entities moving by themselves, unlike the others */
    private static final Map<EntityKey, CurveMove> entityCurveMap = new ConcurrentHashMap<>();
    /** The maglev tracks' gadgets in Nod-Krai */
    private static final Map<EntityKey, MaglevMapping> maglevMap = new ConcurrentHashMap<>();
    /** By scene id, only the usable ones */
    private static final Map<Integer, List<SceneCurve>> arcLights = new ConcurrentHashMap<>();
    /** The curve ids of the maglev tracks, by scene id */
    private static final Map<Integer, List<Integer>> maglevCurves = new ConcurrentHashMap<>();
    /** The option of the portals in Fontaine, gadget 70330678 */
    private static final int PORTAL_OPTION_ID = 1109;
    private static final int MAGLEV_GADGET_ID = 70294066;
    /** The states: 0 hidden, 1 visible, 2 unlocked */
    private static final int MAGLEV_UNLOCKED = 2;

    public static void load() {
        loadCurveMoveMappings();
        loadRouteMoveMappings();
        loadEntityCurveMappings();
        loadMaglevMappings();
        loadSceneCurves();
        SnezhnayaTrain.loadCurvePoints();
    }

    private static void loadCurveMoveMappings() {
        curveMoveMap.clear();
        try {
            JsonUtils.loadToList(getResourcePath("Server/CurveMoveMapping.json"), CurveMoveMapping.class)
                .forEach(entry -> curveMoveMap.put(new EntityKey(entry.getSceneId(), entry.getGroupId(), entry.getConfigId()), entry));
            logger.debug("Loaded {} curve move mappings.", curveMoveMap.size());
        } catch (IOException | NullPointerException e) {
            logger.error("Unable to load curve move mappings.", e);
        }
    }

    private static void loadRouteMoveMappings() {
        routeMoveMap.clear();
        try {
            JsonUtils.loadToList(getResourcePath("Server/RouteMoveMapping.json"), RouteMoveMapping.class)
                .forEach(entry -> routeMoveMap.put(new EntityKey(entry.getSceneId(), entry.getGroupId(), entry.getConfigId()), entry.getMove()));
            logger.debug("Loaded {} route move mappings.", routeMoveMap.size());
        } catch (IOException | NullPointerException e) {
            logger.error("Unable to load route move mappings.", e);
        }
    }

    private static void loadEntityCurveMappings() {
        entityCurveMap.clear();
        try {
            JsonUtils.loadToList(getResourcePath("Server/EntityCurveMapping.json"), CurveMoveMapping.class)
                .forEach(entry -> entityCurveMap.put(new EntityKey(entry.getSceneId(), entry.getGroupId(), entry.getConfigId()), entry.getMove()));
            logger.debug("Loaded {} entity curve mappings.", entityCurveMap.size());
        } catch (IOException | NullPointerException e) {
            logger.error("Unable to load entity curve mappings.", e);
        }
    }

    private static void loadMaglevMappings() {
        maglevMap.clear();
        try {
            JsonUtils.loadToList(getResourcePath("Server/MaglevMapping.json"), MaglevMapping.class)
                .forEach(entry -> maglevMap.put(new EntityKey(entry.getSceneId(), entry.getGroupId(), entry.getConfigId()), entry));
            logger.debug("Loaded {} maglev mappings.", maglevMap.size());
        } catch (IOException | NullPointerException e) {
            logger.error("Unable to load maglev mappings.", e);
        }
    }

    private static void loadSceneCurves() {
        arcLights.clear();
        maglevCurves.clear();
        try (val files = Files.newDirectoryStream(getResourcePath("BinOutput/LevelDesign/SceneCurves/"), "*.json")) {
            for (val file : files) {
                val scene = JsonUtils.loadToClass(file, SceneCurves.class);
                if (scene.getCurves() == null) continue;
                scene.getCurves().stream().filter(SceneCurve::isUsableArcLight)
                    .forEach(curve -> arcLights.computeIfAbsent(scene.getSceneId(), id -> new ArrayList<>()).add(curve));
                scene.getCurves().stream().filter(SceneCurve::isMaglev)
                    .forEach(curve -> maglevCurves.computeIfAbsent(scene.getSceneId(), id -> new ArrayList<>()).add(curve.getCurveId()));
            }
            logger.debug("Loaded {} ArcLights in {} scenes.", arcLights.values().stream().mapToInt(List::size).sum(), arcLights.size());
            logger.debug("Loaded {} maglev tracks in {} scenes.", maglevCurves.values().stream().mapToInt(List::size).sum(), maglevCurves.size());
        } catch (IOException | RuntimeException e) {
            logger.error("Unable to load the scene curves.", e);
        }
    }

    @Nullable
    public static CurveMove getCurveMove(GameEntity<?> entity) {
        val mapping = curveMoveMap.get(new EntityKey(entity.getScene().getId(), entity.getGroupId(), entity.getConfigId()));
        return mapping != null ? mapping.getMove() : null;
    }

    /**
     * The player's avatar follows the curve mapped to the source entity (e.g. a cannon)
     * @return False if no such curve move is mapped to the source
     */
    public static boolean followCurve(Player player, GameEntity<?> source) {
        val move = getCurveMove(source);
        if (move == null || move.getCurveGroupId() == 0) {
            warnNotMapped("follow curve", source);
            return false;
        }
        player.sendPacket(new PacketAvatarFollowCurveNotify(player, move));
        return true;
    }

    /**
     * The player's avatar enters the curve mapped to the source entity (e.g. an ocean current entrance)
     * @return False if no such curve move is mapped to the source
     */
    public static boolean enterCurve(Player player, GameEntity<?> source) {
        val move = getCurveMove(source);
        if (move == null || move.getCurveId() == 0 || move.getMotionType() == null) {
            warnNotMapped("enter curve", source);
            return false;
        }
        player.sendPacket(new PacketAvatarEnterCurveNotify(move));
        return true;
    }

    /**
     * The player's avatar follows the route mapped to the source entity (e.g. a cannon). Unlike a curve, its points are sent
     * @return False if no route move is mapped to the source
     */
    public static boolean followRoute(Player player, GameEntity<?> source) {
        val move = routeMoveMap.get(new EntityKey(source.getScene().getId(), source.getGroupId(), source.getConfigId()));
        if (move == null) {
            warnNotMapped("follow route", source);
            return false;
        }
        player.sendPacket(new PacketAvatarFollowRouteNotify(player, move));
        return true;
    }

    /**
     * A worktop option which moves the player's avatar, done by the group's script but missing: a portal in Fontaine.
     * TODO: the portal also opens (state 201) while a player is within about 5m, only visual
     */
    public static void onSelectWorktopOption(Player player, GameEntity<?> worktop, int optionId) {
        if (optionId == PORTAL_OPTION_ID) followCurve(player, worktop);
    }

    /**
     * All ArcLights of the player's scene are unlocked: the ones locked by default are told to differ from it. The client does
     * the rest, riding one isn't told to the server. Sent even if there are none, as it replaces the list of the last scene.
     * NOTE: an ArcLight is only visible and usable while the gadget named in its config is spawned (gadgetGroupId, gadgetConfigId),
     *  so that group's script must have it. Those without one in the config are left out: likely unused, none showed when tested
     * TODO: unlock them as the game does, what unlocks each is unknown. The official server likely saves the unlock states by
     *  group, and only sends those of the loaded groups
     */
    public static void unlockArcLights(Player player) {
        val curveIds = arcLights.getOrDefault(player.getSceneId(), List.of()).stream()
            .filter(arcLight -> !arcLight.getSpecificCurveData().isDefaultUnlock())
            .map(SceneCurve::getCurveId).toList();
        player.sendPacket(new PacketArcLightStateUpdateNotify(curveIds));
    }

    /**
     * The curve the entity follows from its creation, started at the current scene time: the client moves it, the server's
     * position stays the same
     * @return Null if it doesn't follow one
     */
    @Nullable
    public static CurveRouteInfo getInitialEntityCurve(GameEntity<?> entity) {
        val move = entityCurveMap.get(new EntityKey(entity.getScene().getId(), entity.getGroupId(), entity.getConfigId()));
        if (move == null) return null;

        val curve = new CurveRouteInfo();
        curve.setCurveGroupId(move.getCurveGroupId());
        curve.setCurveId(move.getPointId()); // the point to start from in this message, not a curve
        curve.setSpeed(move.getSpeed());
        curve.setStartTime(entity.getScene().getSceneTime());
        curve.setStarted(true);
        return curve;
    }

    /**
     * A maglev's gadget tells the client its track by its global values, else the track can't be interacted with. The curve id
     * is split in its lower and upper 16 bits, as a float can't hold it exactly. The ones set by the group's script are kept.
     */
    public static void fillMaglevValues(EntityGadget gadget) {
        if (gadget.getGadgetId() != MAGLEV_GADGET_ID) return;
        val values = gadget.getGlobalAbilityValues();
        if (values.getOrDefault("SGV_Maglev_CurveId_0", 0f) != 0 || values.getOrDefault("SGV_Maglev_CurveId_1", 0f) != 0) return;

        val maglev = maglevMap.get(new EntityKey(gadget.getScene().getId(), gadget.getGroupId(), gadget.getConfigId()));
        if (maglev == null) {
            warnNotMapped("maglev", gadget);
            return;
        }
        values.put("SGV_Maglev_CurveId_0", (float) (maglev.getCurveId() & 0xFFFF));
        values.put("SGV_Maglev_CurveId_1", (float) (maglev.getCurveId() >>> 16));
        values.put("SGV_Maglev_Type", (float) maglev.getType());
    }

    private static void warnNotMapped(String move, GameEntity<?> source) {
        logger.warn("No {} move mapped for entity {} (scene {}, group {}, config {})",
            move, source.getId(), source.getScene().getId(), source.getGroupId(), source.getConfigId());
    }

    /**
     * All maglev tracks of the player's scene are unlocked, else only those unlocked by default in their config can be used, and
     * the others aren't even visible.
     * NOTE: a track is only there while its gadget is, some are longer than the distance at which the gadget is removed
     * TODO: unlock them as the game does, what unlocks each is unknown
     */
    public static void unlockMaglevs(Player player) {
        val states = maglevCurves.getOrDefault(player.getSceneId(), List.of()).stream()
            .map(curveId -> new MaglevStateInfo(curveId, MAGLEV_UNLOCKED)).toList();
        player.sendPacket(new PacketMaglevStateUpdateNotify(states));
    }

    /** The maglev of the curve changes state, told to every player in the scene */
    public static void changeMaglevState(Scene scene, int curveId, int state) {
        logger.debug("Maglev curve {} state changes to {} in scene {}", curveId, state, scene.getId());
        scene.broadcastPacket(new PacketMaglevStateChangeNotify(curveId, state));
    }

    /**
     * The entity starts moving along the curve now, told to every player in the scene.
     * TODO: keep the curve in the gadget, as the one it follows from its creation (see getInitialEntityCurve). A player to whom
     *  it's shown later sees it standing still
     * TODO: the point to start from, always the first one for now
     */
    public static void startEntityCurveMove(GameEntity<?> entity, int curveGroupId, float speed) {
        logger.debug("Entity {} (config {}) starts curve group {} at speed {}", entity.getId(), entity.getConfigId(), curveGroupId, speed);
        entity.getScene().broadcastPacket(new PacketEntityStartCurveMoveNotify(entity, curveGroupId, speed));
    }

    private record EntityKey(int sceneId, int groupId, int configId) {}

    @Data
    public static class CurveMoveMapping {
        private int sceneId;
        private int groupId;
        private int configId;
        private int gadgetId;
        private CurveMove move;
    }

    /** Either follows a curve (templateId, curveGroupId), or enters one (curveId, motionType) */
    @Data
    public static class CurveMove {
        private int pointId;
        private float speed;

        private int templateId;
        private int curveGroupId;

        private int curveId;
        private AvatarCurveMotionType motionType;
    }

    @Data
    public static class MaglevMapping {
        private int sceneId;
        private int groupId;
        private int configId;
        private int curveId;
        /** 0: normal, 1: special, the difference is unknown */
        private int type;
    }

    @Data
    public static class RouteMoveMapping {
        private int sceneId;
        private int groupId;
        private int configId;
        private int gadgetId;
        private RouteMove move;
    }

    @Data
    public static class RouteMove {
        private int templateId;
        private List<PointArrayPoint> points;
    }
}
