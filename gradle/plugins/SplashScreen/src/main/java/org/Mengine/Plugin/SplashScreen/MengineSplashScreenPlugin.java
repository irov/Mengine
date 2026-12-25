package org.Mengine.Plugin.SplashScreen;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.Transformation;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineFragmentEngine;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineListenerEngine;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineListenerActivity;
import org.Mengine.Base.MengineUtils;

public class MengineSplashScreenPlugin extends MengineService implements MengineListenerEngine, MengineListenerActivity {
    public static final String SERVICE_NAME = "SplashScreen";
    public static final boolean SERVICE_EMBEDDING = false;

    protected ImageView m_image;
    protected TextView m_text;

    protected volatile boolean m_differedHideOnResume;

    private Drawable getDrawableSplashScreen(Context _context) {
        Resources resources = _context.getResources();
        Resources.Theme theme = _context.getTheme();
        Drawable drawable = ResourcesCompat.getDrawable(resources, R.drawable.mengine_launchscreen, theme);

        return drawable;
    }

    private ImageView.ScaleType getScaleTypeFromResource(Context _context) {
        Resources resources = _context.getResources();
        
        try {
            int resourceId = resources.getIdentifier("mengine_splashscreen_type", "string", _context.getPackageName());
            
            if (resourceId == 0) {
                return ImageView.ScaleType.FIT_XY;
            }
            
            String scaleTypeString = resources.getString(resourceId).toLowerCase();

            switch (scaleTypeString) {
                case "center":
                    return ImageView.ScaleType.CENTER;
                case "center_crop":
                    return ImageView.ScaleType.CENTER_CROP;
                case "center_inside":
                    return ImageView.ScaleType.CENTER_INSIDE;
                case "fit_center":
                    return ImageView.ScaleType.FIT_CENTER;
                case "fit_start":
                    return ImageView.ScaleType.FIT_START;
                case "fit_end":
                    return ImageView.ScaleType.FIT_END;
                case "fit_xy":
                    return ImageView.ScaleType.FIT_XY;
                case "matrix":
                    return ImageView.ScaleType.MATRIX;
                default:
                    this.logWarning("unknown mengine_splashscreen_type: %s, using FIT_XY", scaleTypeString);
                    return ImageView.ScaleType.FIT_XY;
            }
        } catch (Exception e) {
            this.logWarning("error reading mengine_splashscreen_type: %s, using FIT_XY", e.getMessage());
            return ImageView.ScaleType.FIT_XY;
        }
    }

    private boolean getUseBackgroundFromResource(Context _context) {
        Resources resources = _context.getResources();
        
        try {
            int resourceId = resources.getIdentifier("mengine_splashscreen_use_background", "bool", _context.getPackageName());
            
            if (resourceId == 0) {
                return false;
            }
            
            return resources.getBoolean(resourceId);
        } catch (Exception e) {
            this.logWarning("error reading mengine_splashscreen_use_background: %s, using setImageDrawable", e.getMessage());
            return false;
        }
    }

    private ImageView createBackground(Context _context) {
        ImageView image = new ImageView(_context);
        Drawable mengine_splashscreen = this.getDrawableSplashScreen(_context);
        
        boolean useBackground = this.getUseBackgroundFromResource(_context);
        
        if (useBackground == true) {
            image.setBackground(mengine_splashscreen);
        } else {
            image.setImageDrawable(mengine_splashscreen);

            ImageView.ScaleType scaleType = this.getScaleTypeFromResource(_context);
            image.setScaleType(scaleType);
        }

        ViewGroup.LayoutParams params = new RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.MATCH_PARENT, RelativeLayout.LayoutParams.MATCH_PARENT);
        image.setLayoutParams(params);

        image.setVisibility(View.GONE);

        return image;
    }

    @NonNull
    private TextView createTextUserId(Context _context, String _message) {
        TextView text = new TextView(_context);
        text.setText(_message);
        int mengine_splashscreen_text_color = ContextCompat.getColor(_context, R.color.mengine_splashscreen_text_color);
        text.setTextColor(mengine_splashscreen_text_color);

        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.WRAP_CONTENT, RelativeLayout.LayoutParams.WRAP_CONTENT);
        params.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        params.addRule(RelativeLayout.ALIGN_PARENT_START);

        Resources resources = _context.getResources();

        int mengine_splashscreen_text_margin_left = resources.getDimensionPixelSize(R.dimen.mengine_splashscreen_text_margin_left);
        int mengine_splashscreen_text_margin_bottom = resources.getDimensionPixelSize(R.dimen.mengine_splashscreen_text_margin_bottom);

        params.setMargins(mengine_splashscreen_text_margin_left, 0, 0, mengine_splashscreen_text_margin_bottom);
        text.setLayoutParams(params);

        text.setVisibility(View.GONE);

        return text;
    }

    @Override
    public void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) throws MengineServiceInvalidInitializeException {
        m_differedHideOnResume = false;

        if (MengineFragmentEngine.INSTANCE.isMenginePlatformRun() == true) {
            this.setState("splashscreen.state", "skip");

            return;
        }

        this.setState("splashscreen.state", "init");

        ViewGroup viewGroup = _activity.getContentViewGroup();

        ImageView image = this.createBackground(_activity);

        viewGroup.addView(image);

        m_image = image;

        Resources resources = _activity.getResources();

        boolean mengine_splashscreen_text_enable = resources.getBoolean(R.bool.mengine_splashscreen_text_enable);

        if (mengine_splashscreen_text_enable == true) {
            MengineApplication application = MengineApplication.INSTANCE;

            String userId = application.getUserId();
            String versionName = application.getVersionName();

            String message = String.format("ID: %s | %s", userId, versionName);

            TextView text = this.createTextUserId(_activity, message);

            viewGroup.addView(text);

            m_text = text;
        }

        this.showSplash(_activity);
    }

    @Override
    public void onDestroy(@NonNull MengineActivity _activity) {
        if (m_image != null) {
            m_image.clearAnimation();
            m_image = null;
        }

        if (m_text != null) {
            m_text.clearAnimation();
            m_text = null;
        }
    }

    @Override
    public void onResume(@NonNull MengineActivity _activity) {
        if (m_differedHideOnResume == true) {
            this.logInfo("deferred hide splash screen on resume");

            m_differedHideOnResume = false;

            this.hideSplash(_activity);
        }
    }

    @Override
    public void onMenginePlatformRun(@NonNull MengineApplication _application) {
        this.logInfo("platform run, skip splash screen");

        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logWarning("activity is null, cannot hide splash screen");

            return;
        }

        MengineActivity.ELifecycleState lifecycleState = activity.getLifecycleState();

        if (lifecycleState != MengineActivity.ELifecycleState.ACTIVITY_RESUME) {
            this.logInfo("activity lifecycle state is not ACTIVITY_RESUME, defer hide splash screen");

            m_differedHideOnResume = true;

            return;
        }

        this.logInfo("hide splash screen on platform run");

        this.hideSplash(activity);
    }

    private void showSplash(@NonNull MengineActivity _activity) {
        this.setState("splashscreen.state", "show");

        if (m_image == null) {
            this.logWarning("show splash screen failed, image is null");

            return;
        }

        AlphaAnimation showAnimation = new AlphaAnimation(0.f, 1.f);
        Resources resources = _activity.getResources();

        long durationMillis = resources.getInteger(R.integer.mengine_splashscreen_show_duration);

        showAnimation.setDuration(durationMillis);
        showAnimation.setAnimationListener(new Animation.AnimationListener() {
            @Override
            public void onAnimationStart(Animation _animation) {
                MengineSplashScreenPlugin.this.logInfo("start show splash screen");

                if (m_image != null) {
                    m_image.setVisibility(View.VISIBLE);
                    m_image.requestLayout();
                }

                if (m_text != null) {
                    m_text.setVisibility(View.VISIBLE);
                    m_text.requestLayout();
                }
            }

            @Override
            public void onAnimationEnd(Animation _animation) {
                MengineSplashScreenPlugin.this.logInfo("shown splash screen");
            }

            @Override
            public void onAnimationRepeat(Animation _animation) {
                //Empty
            }
        });

        this.logInfo("show splash screen animation duration: %d ms"
            , durationMillis
        );

        m_image.clearAnimation();
        m_image.startAnimation(showAnimation);
    }

    private void hideSplash(@NonNull MengineActivity _activity) {
        this.setState("splashscreen.state", "hide");

        MengineUtils.performOnMainThread(() -> {
            if (MengineUtils.isCurrentActivity(_activity, this.getMengineActivity()) == false) {
                this.logInfo("activity is unavailable, skip hide splash screen");

                return;
            }

            if (m_image == null) {
                this.logWarning("hide splash screen failed, image is null");

                return;
            }

            Animation showAnimation = m_image.getAnimation();

            float alphaFrom = 1.f;
            if (showAnimation != null) {
                long drawTime = m_image.getDrawingTime();
                Transformation transformation = new Transformation();
                showAnimation.getTransformation(drawTime, transformation);
                float imageAlpha = transformation.getAlpha();
                alphaFrom = imageAlpha;
            }

            AlphaAnimation hideAnimation = new AlphaAnimation(alphaFrom, 0.f);

            Resources resources = _activity.getResources();

            long durationMillis = resources.getInteger(R.integer.mengine_splashscreen_hide_duration);

            hideAnimation.setDuration(durationMillis);
            hideAnimation.setAnimationListener(new Animation.AnimationListener() {
                @Override
                public void onAnimationStart(Animation _animation) {
                    MengineSplashScreenPlugin.this.logInfo("start hide splash screen");
                }

                @Override
                public void onAnimationEnd(Animation _animation) {
                    MengineSplashScreenPlugin.this.logInfo("hided splash screen");

                    if (m_image != null) {
                        m_image.setVisibility(View.GONE);
                        m_image.requestLayout();
                    }

                    if (m_text != null) {
                        m_text.setVisibility(View.GONE);
                        m_text.requestLayout();
                    }

                    MengineSplashScreenPlugin.this.removeSplash(_activity);
                }

                @Override
                public void onAnimationRepeat(Animation _animation) {
                    //Empty
                }
            });

            this.logInfo("hide splash screen animation duration: %d ms"
                , durationMillis
            );

            m_image.clearAnimation();
            m_image.startAnimation(hideAnimation);
        });
    }

    private void removeSplash(@NonNull MengineActivity _activity) {
        this.logInfo("remove splash screen");

        this.setState("splashscreen.state", "removed");

        ViewGroup viewGroup = _activity.getContentViewGroup();

        if (m_image != null) {
            m_image.clearAnimation();
            if (viewGroup != null) {
                viewGroup.removeView(m_image);
            }
            m_image = null;
        }

        if (m_text != null) {
            m_text.clearAnimation();
            if (viewGroup != null) {
                viewGroup.removeView(m_text);
            }
            m_text = null;
        }
    }
}