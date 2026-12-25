package emu.grasscutter.game.entity;

import emu.grasscutter.game.entity.create_config.CreateGadgetEntityConfig;
import emu.grasscutter.game.world.Scene;
import emu.grasscutter.server.packet.send.PacketServerGlobalValueChangeNotify;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.val;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.train.SnezhnayaTrainState;

import java.util.List;

/** A train in Snezhnaya, with its trip if any. See SnezhnayaTrain */
@Getter
public class EntitySnezhnayaTrain extends EntityGadget {
    /** See CallingStop for its values */
    private static final String SGV_CALLING_STOP_KEY = "SGV_SnezhnayaTrain_PlayerCallingStop";

    private SnezhnayaTrainState tripState = SnezhnayaTrainState.NONE;
    /** From the source to the target. Only the target once arrived, empty without a trip */
    private List<Integer> stations = List.of();
    /** The first ones of the trip's stations, the source included */
    private List<Integer> passedStations = List.of();

    public EntitySnezhnayaTrain(Scene scene, CreateGadgetEntityConfig config) {
        super(scene, config);
    }

    public void startTrip(List<Integer> stations) {
        this.tripState = SnezhnayaTrainState.RUNNING;
        this.stations = List.copyOf(stations);
        this.passedStations = this.stations.subList(0, 1);
    }

    /** @return False if it's not a station of the trip, or already passed */
    public boolean passStation(int stationId) {
        val index = this.stations.indexOf(stationId);
        if (index < this.passedStations.size()) return false;
        this.passedStations = this.stations.subList(0, index + 1);
        return true;
    }

    public void arrive() {
        this.tripState = SnezhnayaTrainState.STOPPED;
        this.stations = this.stations.subList(this.stations.size() - 1, this.stations.size());
        this.passedStations = this.stations;
    }

    public void clearTrip() {
        this.tripState = SnezhnayaTrainState.NONE;
        this.stations = List.of();
        this.passedStations = List.of();
    }

    /** Changes the value and tells the players */
    public void sgvChangeCallingStop(CallingStop callingStop) {
        getGlobalAbilityValues().put(SGV_CALLING_STOP_KEY, callingStop.getValue());
        getScene().broadcastPacket(new PacketServerGlobalValueChangeNotify(this, SGV_CALLING_STOP_KEY, callingStop.getValue()));
    }

    /** Chooses the modifier in the train's ability (PlayerCallingStopManager), each resets the doors when added */
    @Getter
    @RequiredArgsConstructor
    public enum CallingStop {
        /** No modifier, on a departure */
        NONE(0f),
        /** PlayerCallingStop, called or stopped at the end of a trip */
        STOP(1f),
        /** PlayerCallingStop_Parking, in a depot. Not used yet */
        PARKING(2f);

        private final float value;
    }
}
