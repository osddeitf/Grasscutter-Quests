package emu.grasscutter.scripts.server_lua_calls;

import emu.grasscutter.game.entity.EntityVehicle;
import emu.grasscutter.game.mechanics.MovementMechanics;
import emu.grasscutter.scripts.SceneScriptManager;
import lombok.val;
import org.anime_game_servers.gi_lua.models.ScriptArgs;

/** SLC_Flamingo_DoTeleport: a flamingo in Natlan sends the player's saurian along its curve, and restores its phlogiston */
public class FlamingoDoTeleport extends ServerLuaCallHandler {
    @Override
    public boolean handle(SceneScriptManager scriptManager, ScriptArgs args) {
        val source = getSource(scriptManager, args);
        val player = getPlayer(scriptManager, args);
        if (source == null || player == null) return false;
        if (!MovementMechanics.followCurve(player, source)) return false;

        // TODO: the gadget's ability does this with a ChangePhlogiston of 1, likely a share of the maximum, but only 1 point is
        //  added as that isn't supported yet. The player's own phlogiston is left as is
        player.getScene().getVehiclesOf(player).forEach(EntityVehicle::restorePhlogiston);
        return true;
    }
}
