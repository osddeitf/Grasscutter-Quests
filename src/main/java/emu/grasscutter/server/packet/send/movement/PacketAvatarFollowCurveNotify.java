package emu.grasscutter.server.packet.send.movement;

import emu.grasscutter.game.mechanics.MovementMechanics.CurveMove;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.BaseTypedPacket;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.AvatarFollowCurveNotify;

public class PacketAvatarFollowCurveNotify extends BaseTypedPacket<AvatarFollowCurveNotify> {
    public PacketAvatarFollowCurveNotify(Player player, CurveMove move) {
        super(new AvatarFollowCurveNotify());
        proto.setTemplateId(move.getTemplateId());
        proto.setPointId(move.getPointId());
        proto.setSpeed(move.getSpeed());
        proto.setCurveGroupId(move.getCurveGroupId());
        // Who moves: the vehicle if set, else the avatar. The client ignores the packet if that's not the player's current state
        proto.setVehicleMove(!player.getScene().getVehiclesOf(player).isEmpty());
    }
}
