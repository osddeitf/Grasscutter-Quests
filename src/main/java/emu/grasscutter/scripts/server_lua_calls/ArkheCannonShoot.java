package emu.grasscutter.scripts.server_lua_calls;

import emu.grasscutter.game.mechanics.MovementMechanics;
import emu.grasscutter.scripts.SceneScriptManager;
import lombok.val;
import org.anime_game_servers.gi_lua.models.ScriptArgs;

/** SLC_ArkheCannon_Shoot: a cannon in Fontaine shoots the player's avatar along its curve */
public class ArkheCannonShoot extends ServerLuaCallHandler {
    @Override
    public boolean handle(SceneScriptManager scriptManager, ScriptArgs args) {
        val source = getSource(scriptManager, args);
        val player = getPlayer(scriptManager, args);
        if (source == null || player == null) return false;

        // TODO: the other cannons, with the same gadgets and ability, move the avatar through a point array instead
        //  (AvatarFollowRouteNotify). Those points are server only, unknown but for a few recorded ones
        if (MovementMechanics.getCurveMove(source) == null) {
            logger.warn("[LUA] Cannon of group {}, config {} has no curve mapped, likely uses a point array: not supported",
                source.getGroupId(), source.getConfigId());
            return false;
        }
        return MovementMechanics.followCurve(player, source);
    }
}
