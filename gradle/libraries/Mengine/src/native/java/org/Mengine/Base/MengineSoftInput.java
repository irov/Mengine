package org.Mengine.Base;

import android.content.Context;
import android.os.IBinder;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;

public class MengineSoftInput extends View implements View.OnKeyListener {
    public static final MengineTag TAG = MengineTag.of("MNGSoftInput");

    protected InputMethodManager m_imm;
    protected View m_prevView;

    public MengineSoftInput(Context _context, View _prevView) {
        super(_context);

        InputMethodManager imm = _context.getSystemService(InputMethodManager.class);

        m_imm = imm;

        m_prevView = _prevView;

        this.setFocusableInTouchMode(true);
        this.setFocusable(true);
        this.setOnKeyListener(this);
    }

    public void handleDestroy() {
        m_imm = null;
        m_prevView = null;

        this.setFocusable(false);
        this.setFocusableInTouchMode(false);
        this.setOnKeyListener(null);
    }

    @Override
    public boolean onCheckIsTextEditor() {
        return true;
    }

    @Override
    public InputConnection onCreateInputConnection(EditorInfo _outAttrs) {
        _outAttrs.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        _outAttrs.imeOptions = EditorInfo.IME_ACTION_DONE;

        InputConnection connection = new BaseInputConnection(this, false);

        return connection;
    }

    @Override
    public boolean onKey(View _v, int _keyCode, KeyEvent _event) {
        int action = _event.getAction();

        if (action == KeyEvent.ACTION_UP && _keyCode == KeyEvent.KEYCODE_ENTER) {
            this.hideKeyboard();
        }

        if (m_prevView.dispatchKeyEvent(_event) == false) {
            return false;
        }

        return true;
    }

    @Override
    public boolean onKeyPreIme(int _keyCode, @NonNull KeyEvent _event) {
        int action = _event.getAction();

        if (action == KeyEvent.ACTION_UP && _keyCode == KeyEvent.KEYCODE_BACK) {
            this.hideKeyboard();
        }

        if (super.onKeyPreIme(_keyCode, _event) == false) {
            return false;
        }

        return true;
    }

    public void showKeyboard() {
        if (m_imm == null) {
            return;
        }

        this.post(() -> {
            this.requestFocus();

            m_imm.showSoftInput(this, 0);

            MengineLog.logMessage(TAG, "input method show succesful");
        });
    }

    public void hideKeyboard() {
        if (m_imm == null) {
            return;
        }

        this.post(() -> {
            IBinder windowToken = this.getWindowToken();
            m_imm.hideSoftInputFromWindow(windowToken, 0);

            MengineLog.logMessage(TAG, "input method hide succesful");

            m_prevView.requestFocus();
        });
    }

    public boolean isShowKeyboard() {
        if (m_imm == null) {
            return false;
        }

        if (m_imm.isActive(this) == false) {
            return false;
        }

        return true;
    }
}
