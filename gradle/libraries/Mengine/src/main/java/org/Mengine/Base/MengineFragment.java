package org.Mengine.Base;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MengineFragment<L extends MengineServiceInterface> implements MengineFragmentInterface {
    protected final Class<L> m_listenerClass;

    protected final List<L> m_listeners = new ArrayList<>();

    MengineFragment(@NonNull Class<L> _listenerClass) {
        m_listenerClass = _listenerClass;
    }

    public List<L> getListeners() {
        return m_listeners;
    }

    @SuppressWarnings("unchecked")
    @Override
    public void explainServiceListeners(@NonNull MengineServiceInterface _service) {
        if (m_listenerClass.isInstance(_service)) {
            L listener = (L) _service;

            m_listeners.add(listener);
        }
    }

    private static String buildJsonArgs(List<?> _args) {
        StringBuilder sb = new StringBuilder();

        sb.append("[");

        for (int i = 0; i != _args.size(); ++i) {
            Object arg = _args.get(i);

            if (i != 0) {
                sb.append(",");
            }

            if (arg == null) {
                sb.append("null");
            } else if (arg instanceof String) {
                sb.append("\"");
                sb.append(arg);
                sb.append("\"");
            } else if (arg instanceof Number) {
                sb.append(arg);
            } else if (arg instanceof Boolean) {
                sb.append(arg);
            } else {
                sb.append("\"");
                sb.append(arg);
                sb.append("\"");
            }
        }

        sb.append("]");

        return sb.toString();
    }

    private void logException(Object _propagate, L _listener, Throwable _t, List<?> _args) {
        MengineTag tag = _listener.getServiceTag();

        MengineLog.logException(tag, _t
            , Map.of(
            "propagate", _propagate.getClass().getSimpleName(),
            "listener", _listener.getServiceName(),
            "args", MengineFragment.buildJsonArgs(_args)
            )
        );
    }

    protected void propagate(MenginePropagateV0<? super L> _propagate) {
        List<L> listeners = this.getListeners();

        for (L listener : listeners) {
            if (listener.onAvailable(MengineApplication.INSTANCE) == false) {
                continue;
            }

            try {
                _propagate.call(listener, MengineApplication.INSTANCE);
            } catch (Throwable exception) {
                this.logException(_propagate, listener, exception, List.of());
            }
        }
    }

    protected <A1> void propagate(MenginePropagateV1<? super L, A1> _propagate, A1 _a1) {
        List<L> listeners = this.getListeners();

        for (L listener : listeners) {
            if (listener.onAvailable(MengineApplication.INSTANCE) == false) {
                continue;
            }

            try {
                _propagate.call(listener, MengineApplication.INSTANCE, _a1);
            } catch (Throwable exception) {
                this.logException(_propagate, listener, exception, List.of(_a1));
            }
        }
    }

    protected <A1, A2> void propagate(MenginePropagateV2<? super L, A1, A2> _propagate, A1 _a1, A2 _a2) {
        List<L> listeners = this.getListeners();

        for (L listener : listeners) {
            if (listener.onAvailable(MengineApplication.INSTANCE) == false) {
                continue;
            }

            try {
                _propagate.call(listener, MengineApplication.INSTANCE, _a1, _a2);
            } catch (Throwable exception) {
                this.logException(_propagate, listener, exception, List.of(_a1, _a2));
            }
        }
    }

    protected <A1, A2, A3> void propagate(MenginePropagateV3<? super L, A1, A2, A3> _propagate, A1 _a1, A2 _a2, A3 _a3) {
        List<L> listeners = this.getListeners();

        for (L listener : listeners) {
            if (listener.onAvailable(MengineApplication.INSTANCE) == false) {
                continue;
            }

            try {
                _propagate.call(listener, MengineApplication.INSTANCE, _a1, _a2, _a3);
            } catch (Throwable exception) {
                this.logException(_propagate, listener, exception, List.of(_a1, _a2, _a3));
            }
        }
    }

    protected <A1, A2, A3, A4> void propagate(MenginePropagateV4<? super L, A1, A2, A3, A4> _propagate, A1 _a1, A2 _a2, A3 _a3, A4 _a4) {
        List<L> listeners = this.getListeners();

        for (L listener : listeners) {
            if (listener.onAvailable(MengineApplication.INSTANCE) == false) {
                continue;
            }

            try {
                _propagate.call(listener, MengineApplication.INSTANCE, _a1, _a2, _a3, _a4);
            } catch (Throwable exception) {
                this.logException(_propagate, listener, exception, List.of(_a1, _a2, _a3, _a4));
            }
        }
    }

    protected <A1, A2, A3, A4, A5> void propagate(MenginePropagateV5<? super L, A1, A2, A3, A4, A5> _propagate, A1 _a1, A2 _a2, A3 _a3, A4 _a4, A5 _a5) {
        List<L> listeners = this.getListeners();

        for (L listener : listeners) {
            if (listener.onAvailable(MengineApplication.INSTANCE) == false) {
                continue;
            }

            try {
                _propagate.call(listener, MengineApplication.INSTANCE, _a1, _a2, _a3, _a4, _a5);
            } catch (Throwable exception) {
                this.logException(_propagate, listener, exception, List.of(_a1, _a2, _a3, _a4, _a5));
            }
        }
    }

    protected boolean propagateB(MenginePropagateB0<? super L> _propagate) {
        List<L> listeners = this.getListeners();

        for (L listener : listeners) {
            if (listener.onAvailable(MengineApplication.INSTANCE) == false) {
                continue;
            }

            try {
                if (_propagate.call(listener, MengineApplication.INSTANCE) == true) {
                    return true;
                }
            } catch (Throwable exception) {
                this.logException(_propagate, listener, exception, List.of());
            }
        }

        return false;
    }

    protected <A1> boolean propagateB(MenginePropagateB1<? super L, A1> _propagate, A1 _a1) {
        List<L> listeners = this.getListeners();

        for (L listener : listeners) {
            if (listener.onAvailable(MengineApplication.INSTANCE) == false) {
                continue;
            }

            try {
                if (_propagate.call(listener, MengineApplication.INSTANCE, _a1) == true) {
                    return true;
                }
            } catch (Throwable exception) {
                this.logException(_propagate, listener, exception, List.of(_a1));
            }
        }

        return false;
    }

    protected <A1, A2> boolean propagateB(MenginePropagateB2<? super L, A1, A2> _propagate, A1 _a1, A2 _a2) {
        List<L> listeners = this.getListeners();

        for (L listener : listeners) {
            if (listener.onAvailable(MengineApplication.INSTANCE) == false) {
                continue;
            }

            try {
                if (_propagate.call(listener, MengineApplication.INSTANCE, _a1, _a2) == true) {
                    return true;
                }
            } catch (Throwable exception) {
                this.logException(_propagate, listener, exception, List.of(_a1, _a2));
            }
        }

        return false;
    }

    protected <A1, A2, A3> boolean propagateB(MenginePropagateB3<? super L, A1, A2, A3> _propagate, A1 _a1, A2 _a2, A3 _a3) {
        List<L> listeners = this.getListeners();

        for (L listener : listeners) {
            if (listener.onAvailable(MengineApplication.INSTANCE) == false) {
                continue;
            }

            try {
                if (_propagate.call(listener, MengineApplication.INSTANCE, _a1, _a2, _a3) == true) {
                    return true;
                }
            } catch (Throwable exception) {
                this.logException(_propagate, listener, exception, List.of(_a1, _a2, _a3));
            }
        }

        return false;
    }

    protected <A1, A2, A3, A4> boolean propagateB(MenginePropagateB4<? super L, A1, A2, A3, A4> _propagate, A1 _a1, A2 _a2, A3 _a3, A4 _a4) {
        List<L> listeners = this.getListeners();

        for (L listener : listeners) {
            if (listener.onAvailable(MengineApplication.INSTANCE) == false) {
                continue;
            }

            try {
                if (_propagate.call(listener, MengineApplication.INSTANCE, _a1, _a2, _a3, _a4) == true) {
                    return true;
                }
            } catch (Throwable exception) {
                this.logException(_propagate, listener, exception, List.of(_a1, _a2, _a3, _a4));
            }
        }

        return false;
    }

    protected <A1, A2, A3, A4, A5> boolean propagateB(MenginePropagateB5<? super L, A1, A2, A3, A4, A5> _propagate, A1 _a1, A2 _a2, A3 _a3, A4 _a4, A5 _a5) {
        List<L> listeners = this.getListeners();

        for (L listener : listeners) {
            if (listener.onAvailable(MengineApplication.INSTANCE) == false) {
                continue;
            }

            try {
                if (_propagate.call(listener, MengineApplication.INSTANCE, _a1, _a2, _a3, _a4, _a5) == true) {
                    return true;
                }
            } catch (Throwable exception) {
                this.logException(_propagate, listener, exception, List.of(_a1, _a2, _a3, _a4, _a5));
            }
        }

        return false;
    }
}