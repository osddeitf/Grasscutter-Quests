package emu.grasscutter.server.packet.send.movement;

import emu.grasscutter.net.packet.BaseTypedPacket;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.MaglevStateInfo;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.MaglevStateUpdateNotify;

import java.util.List;

public class PacketMaglevStateUpdateNotify extends BaseTypedPacket<MaglevStateUpdateNotify> {
    public PacketMaglevStateUpdateNotify(List<MaglevStateInfo> states) {
        super(new MaglevStateUpdateNotify(states));
    }
}
