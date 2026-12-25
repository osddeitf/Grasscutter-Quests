package emu.grasscutter.server.packet.send.movement;

import emu.grasscutter.net.packet.BaseTypedPacket;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.MaglevStateChangeNotify;

public class PacketMaglevStateChangeNotify extends BaseTypedPacket<MaglevStateChangeNotify> {
    public PacketMaglevStateChangeNotify(int curveId, int state) {
        super(new MaglevStateChangeNotify(curveId, state));
    }
}
