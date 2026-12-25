package emu.grasscutter.server.packet.recv;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.mechanics.SnezhnayaTrain;
import emu.grasscutter.net.packet.TypedPacketHandler;
import emu.grasscutter.server.game.GameSession;
import lombok.val;
import org.anime_game_servers.gi_lua.models.ScriptArgs;
import org.anime_game_servers.gi_lua.models.constants.EventType;
import org.anime_game_servers.multi_proto.gi.messages.scene.script.ClientScriptEventNotify;

public class HandlerClientScriptEventNotify extends TypedPacketHandler<ClientScriptEventNotify> {
    // TODO: belongs in EventType, move it there on the next update of the library
    /** A gadget reached a point of the curve it follows: its config id, the curve and the point's index */
    private static final int EVENT_CURVE_POINT_ARRIVAL = 5201;

	@Override
    public void handle(GameSession session, byte[] header, ClientScriptEventNotify req) throws Exception {
        Grasscutter.getLogger().info("called ClientScriptEventNotify with type {}", req.getEventType());
        val scriptManager = session.getPlayer().getScene().getScriptManager();
        val args = new ScriptArgs(0, req.getEventType())
            .setSourceEntityId(req.getSourceEntityId())
            .setTargetEntityId(req.getTargetEntityId());

        for (int i = 0; i < req.getParamList().size(); i++) {
            switch (i) {
                case 0 -> args.setParam1(req.getParamList().get(i));
                case 1 -> args.setParam2(req.getParamList().get(i));
                case 2 -> args.setParam3(req.getParamList().get(i));
            }
        }
        if (req.getEventType() == EventType.EVENT_AVATAR_NEAR_PLATFORM) {
            val entity = scriptManager.getScene().getEntityById(req.getSourceEntityId());
            if(entity != null){
                args.setParam1(entity.getConfigId());
            }
        }
        if (req.getEventType() == EVENT_CURVE_POINT_ARRIVAL) {
            args.setParam3(args.getParam2());
            args.setParam2(args.getParam1());
            val entity = scriptManager.getScene().getEntityById(req.getSourceEntityId());
            // probably should warn instead
            args.setParam1(entity != null? entity.getConfigId(): 0);
            Grasscutter.getLogger().debug("called ClientScriptEventNotify with type {} param {} {} {}", req.getEventType(),
                args.getParam1(), args.getParam2(), args.getParam3());
            SnezhnayaTrain.onCurvePointArrival(scriptManager.getScene(), entity, args.getParam2(), args.getParam3());
        }

        scriptManager.callEvent(args);
	}
}
