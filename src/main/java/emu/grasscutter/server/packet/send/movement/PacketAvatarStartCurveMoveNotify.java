package emu.grasscutter.server.packet.send.movement;

import emu.grasscutter.game.mechanics.MovementMechanics.CurveMove;
import emu.grasscutter.net.packet.BaseTypedPacket;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.AvatarStartCurveMoveNotify;

public class PacketAvatarStartCurveMoveNotify extends BaseTypedPacket<AvatarStartCurveMoveNotify> {
    public PacketAvatarStartCurveMoveNotify(CurveMove move) {
        super(new AvatarStartCurveMoveNotify());
        proto.setCurveId(move.getCurveId());
        proto.setCurveType(move.getCurveType());
        proto.setPointId(move.getPointId());
        proto.setSpeed(move.getSpeed());
    }
}
