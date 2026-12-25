package emu.grasscutter.server.packet.send.movement;

import emu.grasscutter.game.mechanics.MovementMechanics.CurveMove;
import emu.grasscutter.net.packet.BaseTypedPacket;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.AvatarEnterCurveNotify;

public class PacketAvatarEnterCurveNotify extends BaseTypedPacket<AvatarEnterCurveNotify> {
    public PacketAvatarEnterCurveNotify(CurveMove move) {
        super(new AvatarEnterCurveNotify());
        proto.setCurveId(move.getCurveId());
        proto.setMotionType(move.getMotionType());
        proto.setPointId(move.getPointId());
        proto.setSpeed(move.getSpeed());
    }
}
