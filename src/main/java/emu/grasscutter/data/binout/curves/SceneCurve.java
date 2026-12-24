package emu.grasscutter.data.binout.curves;

import com.google.gson.annotations.SerializedName;
import lombok.Data;

import javax.annotation.Nullable;

/** A curve known to the client, only what the server needs of it */
@Data
public class SceneCurve {
    public static final String KIND_ARC_LIGHT = "ArcLight";
    public static final String KIND_MAGLEV = "Maglev";

    /** Unique within its scene only */
    @SerializedName("_groupID")
    private int curveId;
    @Nullable @SerializedName("_kind")
    private String kind;
    @Nullable @SerializedName("_specificCurveData")
    private SpecificCurveData specificCurveData;

    /** For an ArcLight: its gadget, without which the client neither shows it nor lets it be used */
    @Data
    public static class SpecificCurveData {
        private boolean isDefaultUnlock;
        private int gadgetGroupId;
        private int gadgetConfigId;
    }

    public boolean isMaglev() {
        return KIND_MAGLEV.equals(kind);
    }

    /** Those without a gadget are never shown, likely unused */
    public boolean isUsableArcLight() {
        return KIND_ARC_LIGHT.equals(kind) && specificCurveData != null
            && specificCurveData.getGadgetGroupId() != 0 && specificCurveData.getGadgetConfigId() != 0;
    }
}
