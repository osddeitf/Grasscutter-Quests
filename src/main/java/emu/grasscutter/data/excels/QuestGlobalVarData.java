package emu.grasscutter.data.excels;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Getter;

@ResourceType(name = "QuestGlobalVarConfigData.json")
@EqualsAndHashCode(callSuper = false)
@Data
public class QuestGlobalVarData extends GameResource {
    @Getter(onMethod = @__(@Override))
    private int id;
    private int defaultValue;
}
