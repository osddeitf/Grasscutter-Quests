package emu.grasscutter.server.packet.send.movement;

import emu.grasscutter.data.binout.curves.SceneCurve;
import emu.grasscutter.net.packet.BaseTypedPacket;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.ArcLightStateChangeNotify;

public class PacketArcLightStateChangeNotify extends BaseTypedPacket<ArcLightStateChangeNotify> {
    public PacketArcLightStateChangeNotify(SceneCurve arcLight, boolean isUnlock) {
        super(new ArcLightStateChangeNotify());
        proto.setCurveId(arcLight.getCurveId());
        proto.setUnlock(isUnlock);
        // Must be the config's, else the client shows an ArcLight which can't be used, or the reverse
        proto.setUnlockByDefault(arcLight.getSpecificCurveData().isDefaultUnlock());
    }
}
