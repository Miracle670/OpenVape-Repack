package gg.vape.mapping.runtime;

import gg.vape.reflect.Ornithe189Mappings;
import org.jetbrains.annotations.Nullable;

public class MemberNameRemapTableOrnithe189 extends MemberNameRemapTable {
    @Override
    public void initializeMappings() {
        // The Ornithe table is loaded lazily from the bundled mapping file.
    }

    @Nullable
    @Override
    public MemberLookupSignature lookupFieldMapping(Class<?> ownerClass,
                                                    String fieldName) {
        String runtimeName =
                Ornithe189Mappings.lookupFieldRuntimeName(ownerClass, fieldName);
        if (runtimeName == null) {
            return null;
        }
        return new MemberLookupSignature(runtimeName, null, null);
    }

    @Nullable
    @Override
    public MemberLookupSignature lookupMethodMapping(Class<?> ownerClass,
                                                     String methodName) {
        String runtimeName =
                Ornithe189Mappings.lookupMethodRuntimeName(ownerClass, methodName,
                        null);
        if (runtimeName == null) {
            return null;
        }
        return new MemberLookupSignature(runtimeName, null, null,
                new Class<?>[0]);
    }

    @Nullable
    @Override
    public MemberLookupSignature lookupMethodMapping(Class<?> ownerClass,
                                                     String methodName,
                                                     Class<?>[] parameterTypes) {
        String runtimeName = Ornithe189Mappings.lookupMethodRuntimeName(
                ownerClass, methodName, parameterTypes);
        if (runtimeName == null) {
            return null;
        }
        return new MemberLookupSignature(runtimeName, null, null,
                new Class<?>[0]);
    }

    @Nullable
    @Override
    public MemberLookupSignature lookupMethodMapping(Class<?> ownerClass,
                                                     String methodName,
                                                     Class<?>[] parameterTypes,
                                                     Class<?> returnType) {
        String runtimeName = Ornithe189Mappings.lookupMethodRuntimeName(
                ownerClass, methodName, parameterTypes, returnType);
        if (runtimeName == null) {
            return null;
        }
        return new MemberLookupSignature(runtimeName, null, null,
                new Class<?>[0]);
    }
}
