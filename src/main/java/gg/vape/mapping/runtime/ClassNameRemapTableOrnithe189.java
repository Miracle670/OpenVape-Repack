package gg.vape.mapping.runtime;

import gg.vape.reflect.Ornithe189Mappings;

public class ClassNameRemapTableOrnithe189 extends ClassNameRemapTable {
    @Override
    public String lookupRemappedClassName(String sourceClassName) {
        return Ornithe189Mappings.remapClassName(sourceClassName);
    }
}
