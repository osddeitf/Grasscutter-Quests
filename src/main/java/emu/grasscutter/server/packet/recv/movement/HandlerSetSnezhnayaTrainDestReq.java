package emu.grasscutter.server.packet.recv.movement;

import emu.grasscutter.game.mechanics.SnezhnayaTrain;
import emu.grasscutter.net.packet.TypedPacketPairHandler;
import emu.grasscutter.server.game.GameSession;
import lombok.val;
import org.anime_game_servers.multi_proto.gi.messages.general.Retcode;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.train.SetSnezhnayaTrainDestReq;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.train.SetSnezhnayaTrainDestRsp;

public class HandlerSetSnezhnayaTrainDestReq extends TypedPacketPairHandler<SetSnezhnayaTrainDestReq, SetSnezhnayaTrainDestRsp> {
    @Override
    public boolean handle(GameSession session, byte[] header, SetSnezhnayaTrainDestReq req, SetSnezhnayaTrainDestRsp rsp) {
        val scene = session.getPlayer().getScene();
        val started = scene != null && SnezhnayaTrain.setDestination(scene, req.getStationIdList(), req.getFollowPathList());
        rsp.setRetcode(started ? Retcode.RET_SUCC : Retcode.RET_FAIL);
        rsp.setSourceId(req.getSourceId());
        rsp.setTargetStationId(req.getTargetStationId());
        rsp.setStationIdList(req.getStationIdList());
        rsp.setFollowPathList(req.getFollowPathList());
        return true;
    }
}
