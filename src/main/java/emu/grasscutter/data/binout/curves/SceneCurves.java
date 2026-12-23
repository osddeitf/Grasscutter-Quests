package emu.grasscutter.data.binout.curves;

import lombok.Data;

import javax.annotation.Nullable;
import java.util.List;

/** The curves of a scene, in one or more files per scene */
@Data
public class SceneCurves {
    private int sceneId;
    @Nullable private List<SceneCurve> curves;
}
