package emu.grasscutter.scripts.server_lua_calls;

import emu.grasscutter.game.entity.EntityAvatar;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.entity.EntityVehicle;
import emu.grasscutter.game.entity.create_config.CreateGadgetEntityConfig;
import emu.grasscutter.scripts.SceneScriptManager;
import emu.grasscutter.server.packet.send.PacketScenePlayerLocationNotify;
import emu.grasscutter.utils.Position;
import lombok.val;
import org.anime_game_servers.gi_lua.models.ScriptArgs;
import org.anime_game_servers.multi_proto.gi.messages.scene.VisionType;

import java.util.List;

/**
 * SLC_TryOnMothSpirit: a feather ball hooked in Mondstadt, the player's avatar gets on a moth. The client does the rest, also
 * killing the moth on getting off.
 * As the official server does, a gadget appears first and the moth replaces it, like an indwelled saurian. What the client uses
 * it for is unknown, it looks the same without.
 */
public class TryOnMothSpirit extends ServerLuaCallHandler {
    private static final int MOTH_GADGET_ID = 45003201;
    private static final int TRANSFORM_GADGET_ID = 73110040;

    @Override
    public boolean handle(SceneScriptManager scriptManager, ScriptArgs args) {
        val player = getPlayer(scriptManager, args);
        if (player == null) return false;

        val scene = scriptManager.getScene();
        val avatar = player.getTeamManager().getCurrentAvatarEntity();
        val transformed = new EntityGadget(scene, createConfig(TRANSFORM_GADGET_ID, avatar));
        scene.addEntity(transformed);

        val moth = new EntityVehicle(scene, createConfig(MOTH_GADGET_ID, avatar).setPlayerOwner(player));
        moth.setTransformEntityId(transformed.getId());
        moth.setCurPhlogiston(EntityVehicle.MAX_PHLOGISTON); // as observed, though it's unused
        scene.addVehicle(moth);
        player.sendPacket(new PacketScenePlayerLocationNotify(scene));
        scene.removeEntities(List.of(transformed), VisionType.VISION_MISS);

        val entered = moth.enter(player, avatar.getAvatar().getGuid());
        player.sendPacket(new PacketScenePlayerLocationNotify(scene));
        return entered;
    }

    private static CreateGadgetEntityConfig createConfig(int gadgetId, EntityAvatar avatar) {
        return new CreateGadgetEntityConfig(gadgetId)
            .setBornPos(new Position(avatar.getPosition()).addY(1))
            .setBornRot(new Position(avatar.getRotation()));
    }
}
