package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.mechanics.MovementMechanics.CurveMove;
import emu.grasscutter.net.packet.BaseTypedPacket;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.AvatarFollowCurveNotify;

public class PacketAvatarFollowCurveNotify extends BaseTypedPacket<AvatarFollowCurveNotify> {
    public PacketAvatarFollowCurveNotify(CurveMove move) {
        super(new AvatarFollowCurveNotify());
        proto.setTemplateId(move.getTemplateId());
        proto.setPointId(move.getPointId());
        proto.setSpeed(move.getSpeed());
        proto.setCurveRouteId(move.getCurveRouteId());
    }
}
