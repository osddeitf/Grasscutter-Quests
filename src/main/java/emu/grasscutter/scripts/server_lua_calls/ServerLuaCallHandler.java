package emu.grasscutter.scripts.server_lua_calls;

import emu.grasscutter.Loggers;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.scripts.SceneScriptManager;
import lombok.val;
import org.anime_game_servers.gi_lua.models.ScriptArgs;
import org.slf4j.Logger;

import javax.annotation.Nullable;

/**
 * A ServerLuaCall function (SLC_*) handled in java, for the ones whose lua script is missing.
 * Stateless. A group defining the function in its own script takes precedence.
 */
public abstract class ServerLuaCallHandler {
    protected static final Logger logger = Loggers.getScriptSystem();

    /** @return False if the call couldn't be handled */
    public abstract boolean handle(SceneScriptManager scriptManager, ScriptArgs args);

    /** The entity running the action, e.g. the gadget interacted with */
    @Nullable
    protected GameEntity<?> getSource(SceneScriptManager scriptManager, ScriptArgs args) {
        val source = scriptManager.getScene().getEntityById(args.getSourceEntityId());
        if (source == null) {
            logger.warn("[LUA] {} source entity {} not found", getClass().getSimpleName(), args.getSourceEntityId());
        }
        return source;
    }

    /** The entity targeted by the action, e.g. the one hooked. The same as the source if it has none */
    @Nullable
    protected GameEntity<?> getTarget(SceneScriptManager scriptManager, ScriptArgs args) {
        val target = scriptManager.getScene().getEntityById(args.getTargetEntityId());
        if (target == null) {
            logger.warn("[LUA] {} target entity {} not found", getClass().getSimpleName(), args.getTargetEntityId());
        }
        return target;
    }

    /** The player who triggered the action */
    @Nullable
    protected Player getPlayer(SceneScriptManager scriptManager, ScriptArgs args) {
        val player = scriptManager.getScene().getPlayers().stream()
            .filter(p -> p.getUid() == args.getUid())
            .findFirst().orElse(null);
        if (player == null) {
            logger.warn("[LUA] {} player {} not found in the scene", getClass().getSimpleName(), args.getUid());
        }
        return player;
    }
}
