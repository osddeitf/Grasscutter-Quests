package emu.grasscutter.scripts.server_lua_calls;

import emu.grasscutter.game.mechanics.MovementMechanics;
import emu.grasscutter.scripts.SceneScriptManager;
import lombok.val;
import org.anime_game_servers.gi_lua.models.ScriptArgs;

/** SLC_ArkheCannon_Shoot: a cannon in Fontaine shoots the player's avatar along its curve, or its route */
public class ArkheCannonShoot extends ServerLuaCallHandler {
    @Override
    public boolean handle(SceneScriptManager scriptManager, ScriptArgs args) {
        val source = getSource(scriptManager, args);
        val player = getPlayer(scriptManager, args);
        if (source == null || player == null) return false;

        if (MovementMechanics.getCurveMove(source) != null) return MovementMechanics.followCurve(player, source);
        // TODO: the other cannons, with the same gadgets and ability, move the avatar through a point array instead. Those
        //  points are server only, so only the few recorded ones are mapped
        return MovementMechanics.followRoute(player, source);
    }
}
