package gg.vape.reflect;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Mapping data for Ornithe/Fabric 1.8.9 runtimes (calamus intermediary
 * namespace: classes like {@code net/minecraft/unmapped/C_...}, fields
 * {@code f_...}, methods {@code m_...}).
 */
public final class Ornithe189Mappings {
    private static final String RESOURCE = "/mappings/ornithe189/ornithe.map";
    private static final String RUNTIME_MINECRAFT_CLASS =
            "net/minecraft/client/Minecraft";
    private static final String RUNTIME_MINECRAFT_INSTANCE_FIELD = "f_33079084";
    private static volatile MappingData data;

    private Ornithe189Mappings() {
    }

    public static String remapClassName(String sourceClassName) {
        String normalized = normalizeInternalName(sourceClassName);
        if (normalized == null || normalized.isEmpty()) {
            return null;
        }
        return getData().classNames.get(normalized);
    }

    public static Class<?> resolveClass(String sourceClassName,
                                        ClassLoader... preferredLoaders) {
        String normalizedName = normalizeInternalName(sourceClassName);
        if (normalizedName == null || normalizedName.isEmpty()) {
            return null;
        }
        Set<String> candidateNames = new LinkedHashSet<String>();
        candidateNames.add(normalizedName);
        String remappedName = getData().classNames.get(normalizedName);
        if (remappedName != null) {
            candidateNames.add(remappedName);
        }
        Set<ClassLoader> loaders = candidateLoaders(preferredLoaders);
        for (String candidateName : candidateNames) {
            String binaryName = candidateName.replace('/', '.');
            for (ClassLoader loader : loaders) {
                try {
                    return Class.forName(binaryName, false, loader);
                }
                catch (ClassNotFoundException ignored) {
                    // Try the next loader/name pair.
                }
                catch (LinkageError ignored) {
                    // An incompatible class with the same name is not a valid match.
                }
            }
        }
        return null;
    }

    public static boolean isRuntimePresent(ClassLoader... preferredLoaders) {
        for (ClassLoader loader : candidateLoaders(preferredLoaders)) {
            Class<?> minecraftClass = resolveRuntimeClass(
                    RUNTIME_MINECRAFT_CLASS, loader);
            if (minecraftClass == null) {
                continue;
            }
            try {
                Field instance = minecraftClass.getDeclaredField(
                        RUNTIME_MINECRAFT_INSTANCE_FIELD);
                if (Modifier.isStatic(instance.getModifiers())
                        && instance.getType() == minecraftClass) {
                    return true;
                }
            }
            catch (NoSuchFieldException ignored) {
                // Not the intermediary namespace.
            }
            catch (SecurityException ignored) {
                // Inaccessible structure; keep probing loaders.
            }
            catch (LinkageError ignored) {
                // Not a usable class.
            }
        }
        return false;
    }

    public static String lookupFieldRuntimeName(Class<?> ownerClass,
                                                String fieldName) {
        if (ownerClass == null || fieldName == null) {
            return null;
        }
        MappingData mappings = getData();
        String key = internalName(ownerClass) + '#' + fieldName;
        String runtimeName = mappings.fieldNames.get(key);
        if (runtimeName != null) {
            return runtimeName;
        }
        for (Class<?> parent : superTypes(ownerClass)) {
            runtimeName = mappings.fieldNames.get(
                    internalName(parent) + '#' + fieldName);
            if (runtimeName != null) {
                return runtimeName;
            }
        }
        return null;
    }

    public static String lookupMethodRuntimeName(Class<?> ownerClass,
                                                 String methodName,
                                                 Class<?>[] parameterTypes) {
        return lookupMethodRuntimeName(ownerClass, methodName,
                parameterTypes, null);
    }

    public static String lookupMethodRuntimeName(Class<?> ownerClass,
                                                 String methodName,
                                                 Class<?>[] parameterTypes,
                                                 Class<?> returnType) {
        if (ownerClass == null || methodName == null) {
            return null;
        }
        String parameterDescriptor = parameterDescriptor(parameterTypes);
        if (parameterDescriptor == null) {
            return null;
        }
        String fullDescriptor = null;
        if (returnType != null) {
            String returnDescriptor = descriptorFor(returnType);
            if (returnDescriptor != null) {
                fullDescriptor = parameterDescriptor + returnDescriptor;
            }
        }
        MappingData mappings = getData();
        String runtimeName = lookupMethodInOwner(
                mappings, internalName(ownerClass), methodName,
                parameterDescriptor, fullDescriptor);
        if (runtimeName != null) {
            return runtimeName;
        }
        for (Class<?> parent : superTypes(ownerClass)) {
            runtimeName = lookupMethodInOwner(
                    mappings, internalName(parent), methodName,
                    parameterDescriptor, fullDescriptor);
            if (runtimeName != null) {
                return runtimeName;
            }
        }
        return null;
    }

    private static String lookupMethodInOwner(MappingData mappings,
                                              String ownerInternalName,
                                              String methodName,
                                              String parameterDescriptor,
                                              String fullDescriptor) {
        String prefix = ownerInternalName + '#' + methodName + ' ';
        if (fullDescriptor != null) {
            String exact = mappings.methodFullNames.get(prefix + fullDescriptor);
            if (exact != null) {
                return exact;
            }
        }
        return mappings.methodParamNames.get(prefix + parameterDescriptor);
    }

    static String lookupFieldSrgName(Field field) {
        if (field == null) {
            return null;
        }
        MappingData mappings = getData();
        String key = internalName(field.getDeclaringClass())
                + '#' + field.getName();
        return mappings.fieldSrgNames.get(key);
    }

    static String lookupMethodSrgName(Method method) {
        if (method == null) {
            return null;
        }
        try {
            String descriptor = ParameterResolver.methodDescriptor(
                    method.getParameterTypes(), method.getReturnType());
            MappingData mappings = getData();
            String key = internalName(method.getDeclaringClass())
                    + '#' + method.getName() + ' ' + descriptor;
            return mappings.methodSrgNames.get(key);
        }
        catch (Throwable ignored) {
            return null;
        }
    }

    public static int getClassMappingCount() {
        return getData().classNames.size();
    }

    public static int getFieldMappingCount() {
        return getData().fieldNames.size();
    }

    public static int getMethodMappingCount() {
        return getData().methodFullNames.size();
    }

    private static MappingData getData() {
        MappingData result = data;
        if (result != null) {
            return result;
        }
        synchronized (Ornithe189Mappings.class) {
            result = data;
            if (result == null) {
                result = loadMappings();
                data = result;
            }
        }
        return result;
    }

    private static MappingData loadMappings() {
        Map<String, String> classNames = new HashMap<String, String>();
        Map<String, String> fieldNames = new HashMap<String, String>();
        Map<String, String> fieldSrgNames = new HashMap<String, String>();
        Map<String, String> methodFullNames = new HashMap<String, String>();
        Map<String, String> methodParamNames = new HashMap<String, String>();
        Map<String, String> methodSrgNames = new HashMap<String, String>();
        Map<String, String> methodParamBest = new HashMap<String, String>();
        Map<String, String> methodParamBestDescriptor =
                new HashMap<String, String>();

        try (InputStream stream = Ornithe189Mappings.class
                .getResourceAsStream(RESOURCE)) {
            if (stream == null) {
                throw new FileNotFoundException(
                        "Missing mapping resource: " + RESOURCE);
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty() || line.charAt(0) == '#') {
                        continue;
                    }
                    String[] columns = line.split("\t", -1);
                    if ("C".equals(columns[0]) && columns.length >= 3) {
                        classNames.put(columns[1], columns[2]);
                    } else if ("O".equals(columns[0]) && columns.length >= 3) {
                        classNames.put(columns[1], columns[2]);
                    } else if ("F".equals(columns[0]) && columns.length >= 5) {
                        String owner = columns[1];
                        String alias = columns[2];
                        String runtimeField = columns[3];
                        fieldNames.putIfAbsent(owner + '#' + alias,
                                runtimeField);
                        fieldSrgNames.putIfAbsent(
                                owner + '#' + runtimeField, columns[4]);
                    } else if ("M".equals(columns[0]) && columns.length >= 7) {
                        String owner = columns[1];
                        String alias = columns[2];
                        String runtimeMethod = columns[3];
                        String parameterDesc = columns[4];
                        String fullDesc = columns[5];
                        String srgName = columns[6];
                        String baseKey = owner + '#' + alias + ' ';
                        methodFullNames.putIfAbsent(baseKey + fullDesc,
                                runtimeMethod);
                        String parameterKey = baseKey + parameterDesc;
                        String previousDescriptor =
                                methodParamBestDescriptor.get(parameterKey);
                        if (previousDescriptor == null
                                || fullDesc.compareTo(previousDescriptor) < 0) {
                            methodParamBestDescriptor.put(parameterKey, fullDesc);
                            methodParamBest.put(parameterKey, runtimeMethod);
                        }
                        methodSrgNames.putIfAbsent(
                                owner + '#' + runtimeMethod + ' ' + fullDesc,
                                srgName);
                    }
                }
            }
        }
        catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to load Ornithe 1.8.9 mappings", exception);
        }
        if (classNames.isEmpty() || fieldNames.isEmpty()
                || methodFullNames.isEmpty()) {
            throw new IllegalStateException(
                    "Incomplete Ornithe 1.8.9 mappings in " + RESOURCE);
        }
        methodParamNames.putAll(methodParamBest);
        return new MappingData(classNames, fieldNames, fieldSrgNames,
                methodFullNames, methodParamNames, methodSrgNames);
    }

    private static String descriptorFor(Class<?> type) {
        if (type == null) {
            return null;
        }
        try {
            return ParameterResolver.descriptorFor(type);
        }
        catch (Throwable ignored) {
            return null;
        }
    }

    private static String parameterDescriptor(Class<?>[] parameterTypes) {
        if (parameterTypes == null) {
            return null;
        }
        StringBuilder descriptor = new StringBuilder("(");
        for (Class<?> parameterType : parameterTypes) {
            String typeDescriptor = descriptorFor(parameterType);
            if (typeDescriptor == null) {
                return null;
            }
            descriptor.append(typeDescriptor);
        }
        return descriptor.append(')').toString();
    }

    private static List<Class<?>> superTypes(Class<?> ownerClass) {
        ArrayList<Class<?>> result = new ArrayList<Class<?>>();
        ArrayDeque<Class<?>> queue = new ArrayDeque<Class<?>>();
        Class<?> superclass = ownerClass.getSuperclass();
        if (superclass != null) {
            queue.add(superclass);
        }
        for (Class<?> interfaceClass : ownerClass.getInterfaces()) {
            queue.add(interfaceClass);
        }
        while (!queue.isEmpty()) {
            Class<?> current = queue.poll();
            if (current == null || current == Object.class
                    || !result.add(current)) {
                continue;
            }
            Class<?> parent = current.getSuperclass();
            if (parent != null) {
                queue.add(parent);
            }
            for (Class<?> interfaceClass : current.getInterfaces()) {
                queue.add(interfaceClass);
            }
        }
        return result;
    }

    private static String internalName(Class<?> type) {
        return type.getName().replace('.', '/');
    }

    private static Class<?> resolveRuntimeClass(String runtimeInternalName,
                                                ClassLoader loader) {
        String binaryName = runtimeInternalName.replace('/', '.');
        try {
            return Class.forName(binaryName, false, loader);
        }
        catch (ClassNotFoundException ignored) {
            return null;
        }
        catch (LinkageError ignored) {
            return null;
        }
    }

    private static Set<ClassLoader> candidateLoaders(
            ClassLoader... preferredLoaders) {
        Set<ClassLoader> loaders = new LinkedHashSet<ClassLoader>();
        if (preferredLoaders != null) {
            for (ClassLoader loader : preferredLoaders) {
                if (loader != null) {
                    loaders.add(loader);
                }
            }
        }
        ClassLoader contextLoader =
                Thread.currentThread().getContextClassLoader();
        if (contextLoader != null) {
            loaders.add(contextLoader);
        }
        ClassLoader ownLoader = Ornithe189Mappings.class.getClassLoader();
        if (ownLoader != null) {
            loaders.add(ownLoader);
        }
        try {
            for (Thread thread : Thread.getAllStackTraces().keySet()) {
                String name = thread.getName();
                if ("Client thread".equals(name)
                        || "Render thread".equals(name)
                        || "main".equals(name)) {
                    ClassLoader threadLoader =
                            thread.getContextClassLoader();
                    if (threadLoader != null) {
                        loaders.add(threadLoader);
                    }
                }
            }
        }
        catch (Throwable ignored) {
            // Best effort only.
        }
        try {
            ClassLoader systemLoader = ClassLoader.getSystemClassLoader();
            if (systemLoader != null) {
                loaders.add(systemLoader);
            }
        }
        catch (SecurityException ignored) {
            // The injected runtime loaders above are sufficient.
        }
        return loaders;
    }

    private static String normalizeInternalName(String className) {
        if (className == null) {
            return null;
        }
        String normalized = className.trim().replace('.', '/');
        if (normalized.length() > 2 && normalized.charAt(0) == 'L'
                && normalized.charAt(normalized.length() - 1) == ';') {
            normalized = normalized.substring(1, normalized.length() - 1);
        }
        return normalized;
    }

    private static final class MappingData {
        final Map<String, String> classNames;
        final Map<String, String> fieldNames;
        final Map<String, String> fieldSrgNames;
        final Map<String, String> methodFullNames;
        final Map<String, String> methodParamNames;
        final Map<String, String> methodSrgNames;

        MappingData(Map<String, String> classNames,
                    Map<String, String> fieldNames,
                    Map<String, String> fieldSrgNames,
                    Map<String, String> methodFullNames,
                    Map<String, String> methodParamNames,
                    Map<String, String> methodSrgNames) {
            this.classNames = classNames;
            this.fieldNames = fieldNames;
            this.fieldSrgNames = fieldSrgNames;
            this.methodFullNames = methodFullNames;
            this.methodParamNames = methodParamNames;
            this.methodSrgNames = methodSrgNames;
        }
    }
}
