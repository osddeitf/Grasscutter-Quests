package emu.grasscutter.scripts.server_lua_calls;

import emu.grasscutter.game.mechanics.MovementMechanics;
import emu.grasscutter.scripts.SceneScriptManager;
import lombok.val;
import org.anime_game_servers.gi_lua.models.ScriptArgs;

/** SLC_MothTryOnCurve: a small feather ball hooked while on a moth, which follows the ball's curve. The ball is the target */
public class MothTryOnCurve extends ServerLuaCallHandler {
    @Override
    public boolean handle(SceneScriptManager scriptManager, ScriptArgs args) {
        val ball = getTarget(scriptManager, args);
        val player = getPlayer(scriptManager, args);
        if (ball == null || player == null) return false;
        return MovementMechanics.followCurve(player, ball);
    }
}
