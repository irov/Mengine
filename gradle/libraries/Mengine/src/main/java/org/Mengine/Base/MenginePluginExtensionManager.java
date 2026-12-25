package org.Mengine.Base;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class MenginePluginExtensionManager {
    private static final MengineTag TAG = MengineTag.of("MNGExtMgr");

    private static final Map<String, List<Class<? extends MenginePluginExtensionInterface>>> m_extensions = new HashMap<>();
    private static final Map<String, List<MenginePluginExtensionInterface>> m_instances = new HashMap<>();

    public static void registerExtension(@NonNull String _serviceName, @NonNull Class<? extends MenginePluginExtensionInterface> _clazz) {
        m_extensions.computeIfAbsent(_serviceName, _k -> new ArrayList<>()).add(_clazz);
    }

    public static void loadExtensions(@NonNull String[] _classNames) {
        for (String className : _classNames) {
            try {
                Class.forName(className);
            } catch (ClassNotFoundException e) {
                MengineLog.logError(TAG, "extension class not found: %s", className);
            }
        }
    }

    public static void createExtensions(@NonNull String _serviceName, @NonNull MengineApplication _application) {
        List<Class<? extends MenginePluginExtensionInterface>> classes = m_extensions.get(_serviceName);

        if (classes == null) {
            return;
        }

        List<MenginePluginExtensionInterface> instances = m_instances.computeIfAbsent(_serviceName, _k -> new ArrayList<>());

        for (Class<? extends MenginePluginExtensionInterface> clazz : classes) {
            try {
                MenginePluginExtensionInterface extension = clazz.getDeclaredConstructor().newInstance();
                extension.onExtensionInitialize(_application);

                instances.add(extension);

                MengineLog.logInfo(TAG, "created extension %s for service %s", clazz.getName(), _serviceName);
            } catch (Exception e) {
                MengineLog.logError(TAG, "failed to create extension %s for service %s: %s", clazz.getName(), _serviceName, e.getMessage());
            }
        }
    }

    public static void finalizeExtensions(@NonNull String _serviceName, @NonNull MengineApplication _application) {
        List<MenginePluginExtensionInterface> instances = m_instances.get(_serviceName);

        if (instances == null) {
            return;
        }

        for (MenginePluginExtensionInterface extension : instances) {
            extension.onExtensionFinalize(_application);
        }

        instances.clear();
    }
}
