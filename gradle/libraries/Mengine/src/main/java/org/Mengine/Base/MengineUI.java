package org.Mengine.Base;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.AlignmentSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import java.util.Arrays;
import java.util.List;
import java.util.ArrayList;
import java.util.function.Consumer;

public class MengineUI {
    public static final MengineTag TAG = MengineTag.of("MNGUI");

    public static void showToast(@Nullable MengineActivity _activity, @NonNull String _format, Object ... _args) {
        if (MengineUtils.isActivityAvailable(_activity) == false) {
            MengineLog.logError(TAG, "[ERROR] showToast activity is unavailable format: %s args: %s"
                , _format
                , Arrays.toString(_args)
            );

            return;
        }

        _activity.runOnUiThread(() -> {
            if (MengineUtils.isActivityAvailable(_activity) == false) {
                return;
            }

            String message = MengineLog.buildTotalMsg(_format, _args);

            Toast toast = Toast.makeText(_activity, message, Toast.LENGTH_SHORT);

            toast.show();
        });
    }

    public static void showToastRes(@Nullable MengineActivity _activity, @StringRes int _formatId, Object ... _args) {
        if (_activity == null) {
            MengineLog.logError(TAG, "[ERROR] showToastRes activity is null formatId: %d args: %s"
                , _formatId
                , Arrays.toString(_args)
            );

            return;
        }

        String format = _activity.getString(_formatId, _args);

        MengineUI.showToast(_activity, format);
    }

    public static boolean showOkAlertDialog(@NonNull MengineActivity _activity, Runnable _ok, @NonNull String _title, @NonNull String _format, Object ... _args) {
        if (MengineUI.showOkAlertDialog(_activity, _ok, null, _title, _format, _args) == false) {
            return false;
        }

        return true;
    }

    static boolean showOkAlertDialog(@NonNull MengineActivity _activity, @Nullable Runnable _ok, @Nullable Runnable _cancel, @NonNull String _title, @NonNull String _format, Object ... _args) {
        if (MengineUtils.isActivityAvailable(_activity) == false) {
            MengineLog.logError(TAG, "[ERROR] showOkAlertDialog activity is unavailable title: %s format: %s args: %s"
                , _title
                , _format
                , Arrays.toString(_args)
            );

            return false;
        }

        MengineOperation<Runnable> operation = MengineUI.createDialogOperation("showOkAlertDialog");

        _activity.runOnUiThread(() -> {
            if (MengineUtils.isActivityAvailable(_activity) == false) {
                MengineLog.logError(TAG, "[ERROR] showOkAlertDialog activity became unavailable title: %s"
                    , _title
                );

                operation.complete(_cancel);

                return;
            }

            String message = MengineLog.buildTotalMsg(_format, _args);

            MengineLog.logMessage(TAG, "show [OK] alert dialog title: %s message: %s"
                , _title
                , message
            );

            AlertDialog.Builder builder = new AlertDialog.Builder(_activity);

            builder.setTitle(_title);
            builder.setMessage(message);
            builder.setCancelable(false);
            builder.setPositiveButton("OK", (_dialog, _which) -> {
                if (operation.isCompleted() == true) {
                    return;
                }

                MengineLog.logMessage(TAG, "select [OK] alert dialog OK clicked");

                operation.complete(_ok);

                _dialog.dismiss();
            });

            AlertDialog alert = builder.create();

            alert.show();
        });

        return true;
    }

    public static void showOkAlertDialogRes(@NonNull MengineActivity _activity, Runnable _ok, @StringRes int _titleId, @StringRes int _formatId, Object ... _args) {
        if (_activity == null) {
            MengineLog.logError(TAG, "[ERROR] showOkAlertDialogRes activity is null titleId: %d formatId: %d args: %s"
                , _titleId
                , _formatId
                , Arrays.toString(_args)
            );

            return;
        }

        String title = _activity.getString(_titleId);
        String message = _activity.getString(_formatId, _args);

        MengineUI.showOkAlertDialog(_activity, _ok, title, message);
    }

    public static AlertDialog showProgressAlertDialogRes(@NonNull MengineActivity _activity, @StringRes int _titleId, @StringRes int _messageId) {
        if (MengineUtils.isActivityAvailable(_activity) == false) {
            MengineLog.logError(TAG, "[ERROR] showProgressAlertDialogRes activity is unavailable titleId: %d messageId: %d"
                , _titleId
                , _messageId
            );

            return null;
        }

        String title = _activity.getString(_titleId);
        String message = _activity.getString(_messageId);

        int padding = Math.round(24.f * _activity.getResources().getDisplayMetrics().density);

        FrameLayout container = new FrameLayout(_activity);
        container.setPadding(0, padding, 0, padding);

        ProgressBar progress = new ProgressBar(_activity);
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        );

        container.addView(progress, progressParams);

        AlertDialog.Builder builder = new AlertDialog.Builder(_activity);
        builder.setTitle(title);
        builder.setMessage(message);
        builder.setView(container);
        builder.setCancelable(false);

        AlertDialog alert = builder.create();
        alert.setCanceledOnTouchOutside(false);
        alert.show();

        return alert;
    }

    public static void showAllowPermissionAlertDialog(@NonNull MengineActivity _activity, Runnable _allow, Runnable _denied, @NonNull String _title, @NonNull String _format, Object ... _args) {
        MengineOperation<Runnable> operation = MengineUI.createDialogOperation("showAllowPermissionAlertDialog");

        if (MengineUtils.isActivityAvailable(_activity) == false) {
            MengineLog.logError(TAG, "[ERROR] showAllowPermissionAlertDialog activity is unavailable title: %s format: %s args: %s"
                , _title
                , _format
                , Arrays.toString(_args)
            );

            operation.complete(_denied);

            return;
        }

        _activity.runOnUiThread(() -> {
            if (MengineUtils.isActivityAvailable(_activity) == false) {
                MengineLog.logError(TAG, "[ERROR] showAllowPermissionAlertDialog activity became unavailable title: %s"
                    , _title
                );

                operation.complete(_denied);

                return;
            }

            String message = MengineLog.buildTotalMsg(_format, _args);

            MengineLog.logMessage(TAG, "show [ALLOW PERMISSION] alert dialog title: %s message: %s"
                , _title
                , message
            );

            AlertDialog.Builder builder = new AlertDialog.Builder(_activity);

            builder.setTitle(_title);
            builder.setMessage(message);
            builder.setCancelable(false);
            builder.setPositiveButton("ALLOW", (_dialog, _which) -> {
                if (operation.isCompleted() == true) {
                    return;
                }

                MengineLog.logMessage(TAG, "select [ALLOW PERMISSION] alert dialog ALLOW clicked");

                operation.complete(_allow);

                _dialog.dismiss();
            });
            builder.setNegativeButton("NO THANKS", (_dialog, _id) -> {
                if (operation.isCompleted() == true) {
                    return;
                }

                MengineLog.logMessage(TAG, "select [ALLOW PERMISSION] alert dialog NO clicked");

                operation.complete(_denied);

                _dialog.dismiss();
            });

            AlertDialog alert = builder.create();

            alert.show();
        });
    }

    public static void showAllowPermissionAlertDialogRes(@NonNull MengineActivity _activity, Runnable _allow, Runnable _denied, @StringRes int _titleId, @StringRes int _messageId, Object ... _args) {
        if (_activity ==  null){
            MengineLog.logError(TAG, "[ERROR] showAllowPermissionAlertDialogRes activity is null titleId: %d messageId: %d args: %s"
                , _titleId
                , _messageId
                , Arrays.toString(_args)
            );

            MengineUtils.performOnMainThread(() -> {
                MengineUI.runOutcome(_denied);
            });

            return;
        }

        String title = _activity.getString(_titleId);
        String message = _activity.getString(_messageId, _args);

        MengineUI.showAllowPermissionAlertDialog(_activity, _allow, _denied, title, message);
    }

    public static void showAreYouSureAlertDialog(@NonNull MengineActivity _activity, Runnable _yes, Runnable _cancel, long _delayMillis, @NonNull String _title, @NonNull String _format, Object ... _args) {
        MengineOperation<Runnable> operation = MengineUI.createDialogOperation("showAreYouSureAlertDialog");

        if (MengineUtils.isActivityAvailable(_activity) == false) {
            MengineLog.logError(TAG, "[ERROR] showAreYouSureAlertDialog activity is unavailable title: %s format: %s args: %s"
                , _title
                , _format
                , Arrays.toString(_args)
            );

            operation.complete(_cancel);

            return;
        }

        _activity.runOnUiThread(() -> {
            if (MengineUtils.isActivityAvailable(_activity) == false) {
                MengineLog.logError(TAG, "[ERROR] showAreYouSureAlertDialog activity became unavailable title: %s"
                    , _title
                );

                operation.complete(_cancel);

                return;
            }

            String message = MengineLog.buildTotalMsg(_format, _args);

            MengineLog.logMessage(TAG, "show [ARE YOU SURE] alert dialog title: %s message: %s"
                , _title
                , message
            );

            String AreYouSureText = "\n\nAre you sure?";

            SpannableString spannableMessage = new SpannableString(message + AreYouSureText);

            spannableMessage.setSpan(new StyleSpan(Typeface.BOLD), message.length(), (message + AreYouSureText).length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            spannableMessage.setSpan(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_OPPOSITE), message.length(), spannableMessage.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);

            AlertDialog.Builder builder = new AlertDialog.Builder(_activity);

            builder.setTitle(_title);
            builder.setMessage(spannableMessage);
            builder.setCancelable(false);
            builder.setPositiveButton("YES", (_dialog, _which) -> {
                if (operation.isCompleted() == true) {
                    return;
                }

                MengineLog.logMessage(TAG, "select [ARE YOU SURE] alert dialog YES clicked");

                operation.complete(_yes);

                _dialog.dismiss();
            });
            builder.setNegativeButton("CANCEL", (_dialog, _id) -> {
                if (operation.isCompleted() == true) {
                    return;
                }

                MengineLog.logMessage(TAG, "select [ARE YOU SURE] alert dialog CANCEL clicked");

                operation.complete(_cancel);

                _dialog.dismiss();
            });

            AlertDialog alert = builder.create();

            alert.show();

            int darker_gray = ContextCompat.getColor(_activity, android.R.color.darker_gray);
            int holo_red_light = ContextCompat.getColor(_activity, android.R.color.holo_red_light);

            if (_delayMillis > 0) {
                alert.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(darker_gray);
                alert.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);

                MengineUtils.performOnMainThreadDelayed(() -> {
                    alert.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(holo_red_light);
                    alert.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                }, _delayMillis);
            } else {
                alert.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(holo_red_light);
            }
        });
    }

    public static void showAreYouSureAlertDialogRes(@NonNull MengineActivity _activity, Runnable _yes, Runnable _cancel, long _delayMillis, @StringRes int _titleId, @StringRes int _formatId, Object ... _args) {
        if (_activity == null) {
            MengineLog.logError(TAG, "[ERROR] showAreYouSureAlertDialogRes activity is null titleId: %d formatId: %d args: %s"
                , _titleId
                , _formatId
                , Arrays.toString(_args)
            );

            MengineUtils.performOnMainThread(() -> {
                MengineUI.runOutcome(_cancel);
            });

            return;
        }

        String title = _activity.getString(_titleId);
        String message = _activity.getString(_formatId, _args);

        MengineUI.showAreYouSureAlertDialog(_activity, _yes, _cancel, _delayMillis, title, message);
    }

    public static void showChooseOptionDialog(@NonNull MengineActivity _activity, @NonNull Consumer<Integer> _accept, @NonNull Runnable _cancel, @NonNull List<String> _options, @NonNull String _title) {
        MengineOperation<Runnable> operation = MengineUI.createDialogOperation("showChooseOptionDialog");

        if (MengineUtils.isActivityAvailable(_activity) == false) {
            MengineLog.logError(TAG, "[ERROR] showChooseOptionDialog activity is unavailable title: %s options: %s"
                , _title
                , _options
            );

            operation.complete(_cancel);

            return;
        }

        _activity.runOnUiThread(() -> {
            if (MengineUtils.isActivityAvailable(_activity) == false) {
                MengineLog.logError(TAG, "[ERROR] showChooseOptionDialog activity became unavailable title: %s"
                    , _title
                );

                operation.complete(_cancel);

                return;
            }

            MengineLog.logMessage(TAG, "show [CHOOSE OPTION] title: %s"
                , _title
            );

            int darker_gray = ContextCompat.getColor(_activity, android.R.color.darker_gray);
            int holo_red_light = ContextCompat.getColor(_activity, android.R.color.holo_red_light);

            AlertDialog.Builder builder = new AlertDialog.Builder(_activity);
            builder.setTitle(_title);

            CharSequence[] items = _options.toArray(new CharSequence[0]);

            final Integer [] selectedPos = { -1 };

            builder.setSingleChoiceItems(items, selectedPos[0], (_dialog, _which) -> {
                selectedPos[0] = _which;

                Button positive = ((AlertDialog) _dialog).getButton(AlertDialog.BUTTON_POSITIVE);
                positive.setEnabled(true);
                positive.setTextColor(holo_red_light);
            });

            builder.setCancelable(false);

            builder.setPositiveButton("ACCEPT", (_dialog, _which) -> {
                if (operation.isCompleted() == true) {
                    return;
                }

                Integer option = selectedPos[0];

                MengineLog.logMessage(TAG,"click [CHOOSE OPTION] accept option: %d"
                    , option
                );

                operation.complete(() -> {
                    if (_accept == null) {
                        return;
                    }

                    _accept.accept(option);
                });

                _dialog.dismiss();
            });

            builder.setNegativeButton("CANCEL", (_dialog, _id) -> {
                if (operation.isCompleted() == true) {
                    return;
                }

                MengineLog.logMessage(TAG, "click [CHOOSE OPTION] cancel");

                operation.complete(_cancel);

                _dialog.dismiss();
            });

            AlertDialog alert = builder.create();

            alert.show();

            alert.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(darker_gray);
            alert.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        });
    }

    public static void showChooseOptionDialogRes(@NonNull MengineActivity _activity, @NonNull Consumer<Integer> _accept, @NonNull Runnable _cancel, @NonNull List<Integer> _optionIds, @StringRes int _titleId) {
        if (_activity == null) {
            MengineLog.logError(TAG, "[ERROR] showChooseOptionDialogRes activity is null titleId: %d optionIds: %s"
                , _titleId
                , _optionIds
            );

            MengineUtils.performOnMainThread(() -> {
                MengineUI.runOutcome(_cancel);
            });

            return;
        }

        String title = _activity.getString(_titleId);

        List<String> options = new ArrayList<>(_optionIds.size());
        for (@StringRes int optionId : _optionIds) {
            String option = _activity.getString(optionId);
            options.add(option);
        }

        MengineUI.showChooseOptionDialog(_activity, _accept, _cancel, options, title);
    }

    private static MengineOperation<Runnable> createDialogOperation(@NonNull String _name) {
        return new MengineOperation<>(_name) {
            @Override
            protected void onComplete(@Nullable Runnable _action) {
                MengineUI.runOutcome(_action);
            }
        };
    }

    private static void runOutcome(@Nullable Runnable _outcome) {
        if (_outcome == null) {
            return;
        }

        _outcome.run();
    }

    public static void finishActivityWithAlertDialog(@NonNull MengineActivity _activity, @NonNull String _title, @NonNull String _format, Object ... _args) {
        if (_activity == null) {
            MengineLog.logError(TAG, "[ERROR] finishActivityWithAlertDialog activity is null title: %s format: %s args: %s"
                , _title
                , _format
                , Arrays.toString(_args)
            );

            return;
        }

        MengineLog.logError(TAG, _format, _args);

        MengineUI.showOkAlertDialog(_activity, () -> {
            _activity.finishAndRemoveTask();
        }, _title, _format, _args);
    }

    public static void finishActivityWithAlertDialogRes(@NonNull MengineActivity _activity, @StringRes int _titleId, @StringRes int _messageId, Object ... _args) {
        if (_activity == null) {
            MengineLog.logError(TAG, "[ERROR] finishActivityWithAlertDialogRes activity is null titleId: %d messageId: %d args: %s"
                , _titleId
                , _messageId
                , Arrays.toString(_args)
            );

            return;
        }

        String title = _activity.getString(_titleId);
        String message = _activity.getString(_messageId, _args);

        MengineUI.finishActivityWithAlertDialog(_activity, title, message);
    }
}
