package emu.grasscutter.server.packet.send.movement;

import emu.grasscutter.net.packet.BaseTypedPacket;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.ArcLightStateUpdateNotify;

import java.util.List;

public class PacketArcLightStateUpdateNotify extends BaseTypedPacket<ArcLightStateUpdateNotify> {
    /** @param curveIds The ArcLights whose state differs from their default, not the unlocked ones. Replaces the client's whole list */
    public PacketArcLightStateUpdateNotify(List<Integer> curveIds) {
        super(new ArcLightStateUpdateNotify(curveIds));
    }
}
