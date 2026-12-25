package emu.grasscutter.scripts.server_lua_calls;

import emu.grasscutter.game.mechanics.MovementMechanics;
import emu.grasscutter.scripts.SceneScriptManager;
import lombok.val;
import org.anime_game_servers.gi_lua.models.ScriptArgs;

/**
 * SLC_BackToStartPoint: a bubble in Fontaine carries the player's avatar along its curve.
 * TODO: support the tear shooters (70330474), whose bullets also call this to send the player back to the last checkpoint.
 *  They appear but don't shoot yet, and the checkpoints are tracked by the group's script, which is missing
 */
public class BackToStartPoint extends ServerLuaCallHandler {
    @Override
    public boolean handle(SceneScriptManager scriptManager, ScriptArgs args) {
        val source = getSource(scriptManager, args);
        val player = getPlayer(scriptManager, args);
        if (source == null || player == null) return false;
        return MovementMechanics.followCurve(player, source);
    }
}
