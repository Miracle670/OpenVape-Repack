package gg.vape.value;

import gg.vape.module.Mod;
import gg.vape.module.SubModule;
import gg.vape.module.utility.inventory.cleaner.DescribedOption;
import gg.vape.unmap.ModeOption;

public class SubModuleValue<T extends SubModule>
extends ModeOption
implements DescribedOption {
    private final T instance;
    private String description;

    public SubModuleValue(String name, T instance) {
        super(name);
        this.instance = instance;
    }

    public SubModuleValue(T instance) {
        this(((Mod)instance).getName(), instance);
    }

    public T getInstance() {
        return this.instance;
    }

    @Override
    public String getDescription() {
        return this.description;
    }

    public SubModuleValue<T> setDescription(String description) {
        this.description = description;
        return this;
    }
}
