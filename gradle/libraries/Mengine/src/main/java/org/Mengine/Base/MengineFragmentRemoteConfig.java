package org.Mengine.Base;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

public class MengineFragmentRemoteConfig extends MengineFragment<MengineListenerRemoteConfig> {
    public static MengineFragmentRemoteConfig INSTANCE = null;

    private String m_installationId;
    private Map<String, JSONObject> m_configs = new HashMap<>();
    private Map<String, Integer> m_ids = new HashMap<>();
    private final Object m_syncronizationConfigs = new Object();

    MengineFragmentRemoteConfig() {
        super(MengineListenerRemoteConfig.class);

        INSTANCE = this;
    }

    public void setInstallationId(@NonNull String _installationId) {
        synchronized (m_syncronizationConfigs) {
            m_installationId = _installationId;
        }
    }

    public String getInstallationId() {
        synchronized (m_syncronizationConfigs) {
            return m_installationId;
        }
    }

    public Map<String, JSONObject> getRemoteConfigs() {
        synchronized (m_syncronizationConfigs) {
            return m_configs;
        }
    }

    public Map<String, Integer> getRemoteConfigIds() {
        synchronized (m_syncronizationConfigs) {
            return m_ids;
        }
    }

    public boolean hasRemoteConfig(@NonNull String _name) {
        synchronized (m_syncronizationConfigs) {
            return m_configs.containsKey(_name);
        }
    }

    public JSONObject getRemoteConfig(@NonNull String _name) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            return config;
        }
    }

    public boolean hasRemoteConfigKey(@NonNull String _name, @NonNull String _key) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return false;
            }

            return config.has(_key);
        }
    }

    public boolean getRemoteConfigValueBoolean(@NonNull String _name, @NonNull String _key, boolean _defaultValue) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return _defaultValue;
            }

            return config.optBoolean(_key, _defaultValue);
        }
    }

    public int getRemoteConfigValueInteger(@NonNull String _name, @NonNull String _key, int _defaultValue) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return _defaultValue;
            }

            return config.optInt(_key, _defaultValue);
        }
    }

    public long getRemoteConfigValueLong(@NonNull String _name, @NonNull String _key, long _defaultValue) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return _defaultValue;
            }

            return config.optLong(_key, _defaultValue);
        }
    }

    public double getRemoteConfigValueDouble(@NonNull String _name, @NonNull String _key, double _defaultValue) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return _defaultValue;
            }

            return config.optDouble(_key, _defaultValue);
        }
    }

    public String getRemoteConfigValueString(@NonNull String _name, @NonNull String _key, String _defaultValue) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return _defaultValue;
            }

            return config.optString(_key, _defaultValue);
        }
    }

    public JSONObject getRemoteConfigValueJSONObject(@NonNull String _name, @NonNull String _key) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return null;
            }

            return config.optJSONObject(_key);
        }
    }

    public JSONArray getRemoteConfigValueJSONArray(@NonNull String _name, @NonNull String _key) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return null;
            }

            return config.optJSONArray(_key);
        }
    }

    public boolean hasRemoteConfigSectionKey(@NonNull String _name, @NonNull String _section, @NonNull String _key) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return false;
            }

            JSONObject value = config.optJSONObject(_section);

            if (value == null) {
                return false;
            }

            return value.has(_key);
        }
    }

    public Boolean getRemoteConfigSectionValueBoolean(@NonNull String _name, @NonNull String _section, @NonNull String _key) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return null;
            }

            JSONObject value = config.optJSONObject(_section);

            if (value == null) {
                return null;
            }

            if (value.has(_key) == false) {
                return null;
            }

            return value.optBoolean(_key);
        }
    }

    public Integer getRemoteConfigSectionValueInteger(@NonNull String _name, @NonNull String _section, @NonNull String _key) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return null;
            }

            JSONObject value = config.optJSONObject(_section);

            if (value == null) {
                return null;
            }

            if (value.has(_key) == false) {
                return null;
            }

            return value.optInt(_key);
        }
    }

    public Long getRemoteConfigSectionValueLong(@NonNull String _name, @NonNull String _section, @NonNull String _key) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return null;
            }

            JSONObject value = config.optJSONObject(_section);

            if (value == null) {
                return null;
            }

            if (value.has(_key) == false) {
                return null;
            }

            return value.optLong(_key);
        }
    }

    public Double getRemoteConfigSectionValueDouble(@NonNull String _name, @NonNull String _section, @NonNull String _key) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return null;
            }

            JSONObject value = config.optJSONObject(_section);

            if (value == null) {
                return null;
            }

            if (value.has(_key) == false) {
                return null;
            }

            return value.optDouble(_key);
        }
    }

    public String getRemoteConfigSectionValueString(@NonNull String _name, @NonNull String _section, @NonNull String _key) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return null;
            }

            JSONObject value = config.optJSONObject(_section);

            if (value == null) {
                return null;
            }

            if (value.has(_key) == false) {
                return null;
            }

            return value.optString(_key, null);
        }
    }

    public JSONObject getRemoteConfigSectionValueJSONObject(@NonNull String _name, @NonNull String _section, @NonNull String _key) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return null;
            }

            JSONObject value = config.optJSONObject(_section);

            if (value == null) {
                return null;
            }

            return value.optJSONObject(_key);
        }
    }

    public JSONArray getRemoteConfigSectionValueJSONArray(@NonNull String _name, @NonNull String _section, @NonNull String _key) {
        synchronized (m_syncronizationConfigs) {
            JSONObject config = m_configs.get(_name);

            if (config == null) {
                return null;
            }

            JSONObject value = config.optJSONObject(_section);

            if (value == null) {
                return null;
            }

            return value.optJSONArray(_key);
        }
    }

    public void remoteConfigFetch(@NonNull Map<String, JSONObject> _configs, @NonNull Map<String, Integer> _ids) {
        synchronized (m_syncronizationConfigs) {
            m_configs = _configs;
            m_ids = _ids;
        }
    }

    public void remoteConfigPropagate(boolean _updated) {
        Map<String, JSONObject> configs = this.getRemoteConfigs();
        Map<String, Integer> ids = this.getRemoteConfigIds();

        this.propagate(MengineListenerRemoteConfig::onMengineRemoteConfigFetch, _updated, configs, ids);
    }
}