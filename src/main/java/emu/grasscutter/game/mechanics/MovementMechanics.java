package emu.grasscutter.game.mechanics;

import emu.grasscutter.Loggers;
import emu.grasscutter.data.common.ScenePointArrayData.PointArrayPoint;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.server.packet.send.PacketAvatarFollowCurveNotify;
import emu.grasscutter.server.packet.send.PacketAvatarFollowRouteNotify;
import emu.grasscutter.server.packet.send.PacketAvatarStartCurveMoveNotify;
import emu.grasscutter.utils.JsonUtils;
import lombok.Data;
import lombok.val;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.CurveType;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.IOException;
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
    /** The option of the portals in Fontaine, gadget 70330678 */
    private static final int PORTAL_OPTION_ID = 1109;

    public static void load() {
        loadCurveMoveMappings();
        loadRouteMoveMappings();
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
        if (move == null || move.getCurveRouteId() == 0) {
            warnNotMapped("follow curve", source);
            return false;
        }
        player.sendPacket(new PacketAvatarFollowCurveNotify(move));
        return true;
    }

    /**
     * The player's avatar enters the curve mapped to the source entity (e.g. an ocean current entrance)
     * @return False if no such curve move is mapped to the source
     */
    public static boolean enterCurve(Player player, GameEntity<?> source) {
        val move = getCurveMove(source);
        if (move == null || move.getCurveGroupId() == 0 || move.getCurveType() == null) {
            warnNotMapped("enter curve", source);
            return false;
        }
        player.sendPacket(new PacketAvatarStartCurveMoveNotify(move));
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

    private static void warnNotMapped(String move, GameEntity<?> source) {
        logger.warn("No {} move mapped for entity {} (scene {}, group {}, config {})",
            move, source.getId(), source.getScene().getId(), source.getGroupId(), source.getConfigId());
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

    /** Either follows a curve (templateId, curveRouteId), or enters one (curveGroupId, curveType) */
    @Data
    public static class CurveMove {
        private int pointId;
        private float speed;

        private int templateId;
        private int curveRouteId;

        private int curveGroupId;
        private CurveType curveType;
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
