package emu.grasscutter.scripts.server_lua_calls;

import emu.grasscutter.game.mechanics.MovementMechanics;
import emu.grasscutter.scripts.SceneScriptManager;
import lombok.val;
import org.anime_game_servers.gi_lua.models.ScriptArgs;

/** SLC_CrackInteracted: a phlogiston crack in Natlan, the player's avatar or vehicle follows its curve */
public class CrackInteracted extends ServerLuaCallHandler {
    @Override
    public boolean handle(SceneScriptManager scriptManager, ScriptArgs args) {
        val source = getSource(scriptManager, args);
        val player = getPlayer(scriptManager, args);
        if (source == null || player == null) return false;
        return MovementMechanics.followCurve(player, source);
    }
}
