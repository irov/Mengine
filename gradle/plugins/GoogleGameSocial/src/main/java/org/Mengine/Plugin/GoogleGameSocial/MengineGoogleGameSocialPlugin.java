package org.Mengine.Plugin.GoogleGameSocial;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.IntentSender;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.CommonStatusCodes;
import com.google.android.gms.common.api.ResolvableApiException;
import com.google.android.gms.games.AchievementsClient;
import com.google.android.gms.games.AuthenticationResult;
import com.google.android.gms.games.EventsClient;
import com.google.android.gms.games.GamesClientStatusCodes;
import com.google.android.gms.games.GamesSignInClient;
import com.google.android.gms.games.LeaderboardsClient;
import com.google.android.gms.games.PlayGames;
import com.google.android.gms.games.PlayGamesSdk;
import com.google.android.gms.games.achievement.Achievement;
import com.google.android.gms.games.achievement.AchievementBuffer;
import com.google.android.gms.tasks.Task;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineNetwork;
import org.Mengine.Base.MengineOperation;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineListenerActivity;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;

import org.Mengine.Plugin.GoogleGameSocial.MengineGoogleGameSocialSavedGameOperation.ESavedGameStatus;
import org.Mengine.Plugin.GoogleGameSocial.MengineGoogleGameSocialSavedGameOperation.Result;
import org.Mengine.Plugin.GoogleService.MengineGoogleServicePlugin;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public class MengineGoogleGameSocialPlugin extends MengineService implements MengineListenerApplication, MengineListenerActivity {
    public static final String SERVICE_NAME = "GGameSocial";
    public static final boolean SERVICE_EMBEDDING = true;

    public static final @StringRes int METADATA_SERVER_CLIENT_ID = R.string.mengine_google_game_social_server_client_id;

    private static final Consumer<Boolean> IGNORE_SIGN_IN_RESULT = _authenticated -> {
        //Empty
    };

    private ActivityResultLauncher<Intent> m_achievementLauncher;
    private ActivityResultLauncher<Intent> m_leaderboardLauncher;
    private ActivityResultLauncher<IntentSenderRequest> m_gamesResolutionLauncher;
    private Consumer<Boolean> m_signIn = MengineGoogleGameSocialPlugin.IGNORE_SIGN_IN_RESULT;
    private final List<MengineGoogleGameSocialSavedGameOperation> m_savedGameOperations = new CopyOnWriteArrayList<>();

    private GamesSignInClient m_gamesSignInClient;
    private AchievementsClient m_achievementsClient;
    private LeaderboardsClient m_leaderboardsClient;
    private EventsClient m_eventsClient;

    private volatile boolean m_isAuthenticated = false;

    @Override
    public boolean onAvailable(@NonNull MengineApplication _application) {
        if (MengineGoogleServicePlugin.isGooglePlayServicesAvailable(_application) == false) {
            return false;
        }

        return true;
    }

    @Override
    public void onAppCreate(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        PlayGamesSdk.initialize(_application);
    }

    @Override
    public void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) throws MengineServiceInvalidInitializeException {
        ActivityResultLauncher<Intent> achievementLauncher = _activity.registerForActivityResultIntent(_result -> {
            if (_result.getResultCode() != Activity.RESULT_OK) {
                this.logInfo("achievementLauncher onActivityResult resultCode: %d"
                    , _result.getResultCode()
                );

                this.nativeCall("onGoogleGameSocialShowAchievementCanceled");

                return;
            }

            Intent data = _result.getData();

            this.logInfo("achievementLauncher onActivityResult intent: %s"
                , data
            );

            this.nativeCall("onGoogleGameSocialShowAchievementSuccess");
        });

        m_achievementLauncher = achievementLauncher;

        ActivityResultLauncher<Intent> leaderboardLauncher = _activity.registerForActivityResultIntent(_result -> {
            if (_result.getResultCode() != Activity.RESULT_OK) {
                this.logInfo("leaderboardLauncher onActivityResult resultCode: %d"
                    , _result.getResultCode()
                );

                this.nativeCall("onGoogleGameSocialShowLeaderboardCanceled");

                return;
            }

            Intent data = _result.getData();

            this.logInfo("leaderboardLauncher onActivityResult intent: %s"
                , data
            );

            this.nativeCall("onGoogleGameSocialShowLeaderboardSuccess");
        });

        m_leaderboardLauncher = leaderboardLauncher;

        ActivityResultLauncher<IntentSenderRequest> gamesResolutionLauncher = _activity.registerForActivityResultIntentSender(_result -> {
            if (_result.getResultCode() != Activity.RESULT_OK) {
                this.logInfo("gamesResolutionLauncher onActivityResult resultCode: %d",
                    _result.getResultCode()
                );

                m_signIn.accept(false);

                return;
            }

            Intent data = _result.getData();

            this.logInfo("gamesResolutionLauncher onActivityResult intent: %s",
                data
            );

            this.signInSilently(m_signIn);
        });

        m_gamesResolutionLauncher = gamesResolutionLauncher;

        m_gamesSignInClient = PlayGames.getGamesSignInClient(_activity);
        m_achievementsClient = PlayGames.getAchievementsClient(_activity);
        m_leaderboardsClient = PlayGames.getLeaderboardsClient(_activity);
        m_eventsClient = PlayGames.getEventsClient(_activity);
    }

    @Override
    public void onDestroy(@NonNull MengineActivity _activity) {
        m_signIn.accept(false);

        for (MengineGoogleGameSocialSavedGameOperation request : m_savedGameOperations) {
            request.fail(ESavedGameStatus.ERROR);
        }

        if (m_achievementLauncher != null) {
            m_achievementLauncher.unregister();

            m_achievementLauncher = null;
        }

        if (m_leaderboardLauncher != null) {
            m_leaderboardLauncher.unregister();

            m_leaderboardLauncher = null;
        }

        if (m_gamesResolutionLauncher != null) {
            m_gamesResolutionLauncher.unregister();

            m_gamesResolutionLauncher = null;
        }

        m_gamesSignInClient = null;
        m_achievementsClient = null;
        m_leaderboardsClient = null;
        m_eventsClient = null;
    }

    @Override
    public void onResume(@NonNull MengineActivity _activity) {
        this.signInSilently(MengineGoogleGameSocialPlugin.IGNORE_SIGN_IN_RESULT);
    }

    public boolean isAuthenticated() {
        return m_isAuthenticated;
    }

    public void requestServerAuthCode(int _requestId) {
        if (m_gamesSignInClient == null) {
            this.logError("[ERROR] requestServerAuthCode gamesSignInClient not initialized");

            this.nativeCallServerAuthCodeError(_requestId, new RuntimeException("gamesSignInClient not initialized"));

            return;
        }

        String serverClientId = this.getResourceString(METADATA_SERVER_CLIENT_ID);

        if (serverClientId.isEmpty() == true) {
            this.logError("[ERROR] requestServerAuthCode server client id is empty");

            this.nativeCallServerAuthCodeError(_requestId, new RuntimeException("server client id is empty"));

            return;
        }

        this.logInfo("requestServerAuthCode");

        m_gamesSignInClient.requestServerSideAccess(serverClientId, false).addOnSuccessListener(_serverAuthCode -> {
            if (_serverAuthCode == null || _serverAuthCode.isEmpty() == true) {
                this.logError("[ERROR] requestServerAuthCode returned empty auth code");

                this.nativeCallServerAuthCodeError(_requestId, new RuntimeException("empty server auth code"));

                return;
            }

            this.logInfo("requestServerAuthCode success");

            this.nativeCallServerAuthCodeSuccess(_requestId, _serverAuthCode);
        }).addOnFailureListener(_e -> {
            this.logTaskException(_e, Map.of(
                "method", "requestServerAuthCode"
            ));

            this.nativeCallServerAuthCodeError(_requestId, _e);
        }).addOnCanceledListener(() -> {
            this.logInfo("requestServerAuthCode canceled");

            this.nativeCallServerAuthCodeCanceled(_requestId);
        });
    }

    private void nativeCallServerAuthCodeSuccess(int _requestId, String _serverAuthCode) {
        this.nativeCall("onGoogleGameSocialRequestServerAuthCodeSuccess", _requestId, _serverAuthCode);
    }

    private void nativeCallServerAuthCodeError(int _requestId, Exception _e) {
        this.nativeCall("onGoogleGameSocialRequestServerAuthCodeError", _requestId, _e);
    }

    private void nativeCallServerAuthCodeCanceled(int _requestId) {
        this.nativeCall("onGoogleGameSocialRequestServerAuthCodeCanceled", _requestId);
    }

    private static boolean isConnectionStatusCode(int _statusCode) {
        switch (_statusCode) {
            case CommonStatusCodes.NETWORK_ERROR:
            case CommonStatusCodes.API_NOT_CONNECTED:
            case CommonStatusCodes.CONNECTION_SUSPENDED_DURING_CALL:
            case CommonStatusCodes.RECONNECTION_TIMED_OUT_DURING_UPDATE:
            case CommonStatusCodes.RECONNECTION_TIMED_OUT:
            case GamesClientStatusCodes.NETWORK_ERROR_NO_DATA:
                return true;
            default:
                return false;
        }
    }

    private void logTaskException(@NonNull Exception _e, @NonNull Map<String, Object> _attributes) {
        if (_e instanceof ApiException apiException) {
            int statusCode = apiException.getStatusCode();

            if (MengineGoogleGameSocialPlugin.isConnectionStatusCode(statusCode) == true) {
                this.logWarning("[WARNING] google game social lost the Google Play services connection status: %d attributes: %s message: %s"
                    , statusCode
                    , _attributes
                    , _e.getMessage()
                );

                return;
            }
        }

        this.logException(_e, _attributes);
    }

    private void signInSilently(@NonNull Consumer<Boolean> _completion) {
        if (m_isAuthenticated == true) {
            this.logInfo("signInSilently already authenticated");

            _completion.accept(true);

            return;
        }

        GamesSignInClient client = m_gamesSignInClient;

        if (client == null) {
            this.logError("[ERROR] signInSilently gamesSignInClient not initialized");

            _completion.accept(false);

            return;
        }

        this.logInfo("signInSilently");

        Task<AuthenticationResult> checking = client.isAuthenticated();

        checking.addOnCompleteListener(_isAuthenticatedTask -> {
            if (client != m_gamesSignInClient) {
                return;
            }

            boolean isSuccessful = _isAuthenticatedTask.isSuccessful();

            if (isSuccessful == false) {
                Exception e = _isAuthenticatedTask.getException();

                if (e != null) {
                    this.logTaskException(e, Map.of(
                        "method", "signInSilently"
                    ));
                } else {
                    this.logError("[ERROR] google game social isAuthenticated failed: null exception");
                }

                m_isAuthenticated = false;

                _completion.accept(false);

                return;
            }

            AuthenticationResult result = _isAuthenticatedTask.getResult();

            if (result.isAuthenticated() == false) {
                this.logInfo("signInSilently not authenticated");

                m_isAuthenticated = false;

                _completion.accept(false);

                return;
            }

            this.logInfo("signInSilently isAuthenticated success");

            m_isAuthenticated = true;

            this.activateSemaphore("GoogleGameSocialAuthenticated");

            _completion.accept(true);
        });
    }

    public void signInIntent() {
        MengineUtils.performOnMainThread(() -> {
            this.signInIntent(null, MengineGoogleGameSocialPlugin.IGNORE_SIGN_IN_RESULT);
        });
    }

    private void signInIntent(@Nullable MengineOperation<?> _owner, @NonNull Consumer<Boolean> _completion) {
        if (m_gamesSignInClient == null) {
            this.logError("[ERROR] signInIntent gamesSignInClient not initialized");

            _completion.accept(false);

            return;
        }

        if (m_signIn != MengineGoogleGameSocialPlugin.IGNORE_SIGN_IN_RESULT) {
            this.logInfo("signInIntent already in progress");

            _completion.accept(false);

            return;
        }

        this.logInfo("signInIntent");

        MengineOperation<Boolean> operation = new MengineOperation<>("Play Games sign in") {
            @Override
            protected void onComplete(Boolean _authenticated) {
                m_signIn = MengineGoogleGameSocialPlugin.IGNORE_SIGN_IN_RESULT;

                _completion.accept(_authenticated);
            }
        };

        m_signIn = operation::complete;

        Task<AuthenticationResult> signingIn = m_gamesSignInClient.signIn();

        signingIn.addOnCompleteListener(_task -> {
            if (operation.isCompleted() == true) {
                return;
            }

            if (_task.isSuccessful() == false) {
                Exception e = _task.getException();

                if (e instanceof ResolvableApiException resolvable) {
                    if (_owner != null) {
                        if (_owner.isCompleted() == true) {
                            operation.complete(false);

                            return;
                        }
                    }

                    PendingIntent pendingIntent = resolvable.getResolution();

                    try {
                        IntentSender sender = pendingIntent.getIntentSender();

                        IntentSenderRequest request = new IntentSenderRequest.Builder(sender)
                            .build();

                        if (m_gamesResolutionLauncher != null) {
                            m_gamesResolutionLauncher.launch(request);
                        } else {
                            this.logError("[ERROR] signInIntent gamesResolutionLauncher not available");

                            operation.complete(false);
                        }
                    } catch (Exception ex) {
                        this.logException(ex, Map.of(
                            "method", "signInIntent"
                        ));

                        operation.complete(false);
                    }

                    return;
                }

                if (e != null) {
                    this.logTaskException(e, Map.of(
                        "method", "signInIntent"
                    ));
                } else {
                    this.logError("[ERROR] signInIntent failed: null exception");
                }

                operation.complete(false);

                return;
            }

            AuthenticationResult result = _task.getResult();

            if (result.isAuthenticated() == false) {
                this.logInfo("signInIntent failed");

                m_isAuthenticated = false;

                operation.complete(false);

                return;
            }

            this.logInfo("signInIntent success");

            m_isAuthenticated = true;

            this.activateSemaphore("GoogleGameSocialAuthenticated");

            operation.complete(true);
        });
    }

    public void readSavedGame(String _slot, int _requestId, String _owner, boolean _interactive) {
        MengineGoogleGameSocialReadSavedGame request = new MengineGoogleGameSocialReadSavedGame(this, _requestId, _slot, _owner);

        this.startSavedGame(request, _interactive);
    }

    public void writeSavedGame(String _slot, int _requestId, String _owner, String _expectedFingerprint, String _payload) {
        MengineGoogleGameSocialWriteSavedGame request = new MengineGoogleGameSocialWriteSavedGame(this, _requestId, _slot, _owner, _expectedFingerprint, _payload);

        this.startSavedGame(request, false);
    }

    public void deleteSavedGame(String _slot, int _requestId, String _owner) {
        MengineGoogleGameSocialDeleteSavedGame request = new MengineGoogleGameSocialDeleteSavedGame(this, _requestId, _slot, _owner);

        this.startSavedGame(request, true);
    }

    public void cancelSavedGame(int _requestId) {
        for (MengineGoogleGameSocialSavedGameOperation request : m_savedGameOperations) {
            if (request.getRequestId() != _requestId) {
                continue;
            }

            request.fail(ESavedGameStatus.ERROR);

            return;
        }
    }

    private void startSavedGame(MengineGoogleGameSocialSavedGameOperation _request, boolean _interactive) {
        // The script thread can cancel even before the main thread starts the request.
        m_savedGameOperations.add(_request);

        MengineUtils.performOnMainThread(() -> {
            if (_request.isCompleted() == true) {
                return;
            }

            if (MengineNetwork.isNetworkAvailable() == false) {
                _request.fail(ESavedGameStatus.OFFLINE);

                return;
            }

            MengineActivity activity = this.getMengineActivity();

            if (activity == null) {
                this.logError("[ERROR] startSavedGame Mengine activity not available");

                _request.fail(ESavedGameStatus.ERROR);

                return;
            }

            if (_interactive == false) {
                _request.start(activity);

                return;
            }

            this.signInSilently(_authenticated -> {
                if (_request.isCompleted() == true) {
                    return;
                }

                if (_authenticated == true) {
                    _request.start(activity);

                    return;
                }

                this.signInIntent(_request, _signedIn -> {
                    if (_request.isCompleted() == true) {
                        return;
                    }

                    if (_signedIn == false) {
                        _request.fail(ESavedGameStatus.SIGNED_OUT);

                        return;
                    }

                    _request.start(activity);
                });
            });
        });
    }

    void onSavedGameComplete(MengineGoogleGameSocialSavedGameOperation _request, int _requestId, Result _result) {
        m_savedGameOperations.remove(_request);

        ESavedGameStatus status = _result.status();

        if (status == ESavedGameStatus.SIGNED_OUT) {
            m_isAuthenticated = false;
        }

        String scriptStatus = status.getScriptStatus();
        String player = _result.player();
        String fingerprint = _result.fingerprint();
        List<String> saves = _result.saves();

        this.nativeCall("onGoogleGameSocialSavedGame", _requestId, scriptStatus, player, fingerprint, saves);
    }

    ESavedGameStatus savedGameError(Throwable _error) {
        if (_error instanceof ApiException apiError) {
            int code = apiError.getStatusCode();

            if (code == CommonStatusCodes.SIGN_IN_REQUIRED) {
                this.logInfo("savedGame Play Games sign-in required");

                return ESavedGameStatus.SIGNED_OUT;
            }

            if (code == CommonStatusCodes.INVALID_ACCOUNT) {
                this.logWarning("[WARNING] savedGame invalid Play Games account: %s", apiError.getMessage());

                return ESavedGameStatus.SIGNED_OUT;
            }

            if (code == GamesClientStatusCodes.NETWORK_ERROR_OPERATION_FAILED) {
                return ESavedGameStatus.OFFLINE;
            }

            if (MengineGoogleGameSocialPlugin.isConnectionStatusCode(code) == true) {
                return ESavedGameStatus.OFFLINE;
            }
        }

        if (MengineNetwork.isNetworkAvailable() == false) {
            this.logWarning("[WARNING] savedGame failed offline: %s", _error.getMessage());

            return ESavedGameStatus.OFFLINE;
        }

        this.logException(_error, Map.of("method", "savedGame"));

        return ESavedGameStatus.ERROR;
    }

    public void requestAchievementsState() {
        if (m_isAuthenticated == false) {
            this.logInfo("requestAchievementsState not authenticated");

            this.nativeCall("onGoogleGameSocialRequestAchievementsStateError", new RuntimeException("not authenticated"));

            return;
        }

        if (m_achievementsClient == null) {
            this.logError("[ERROR] requestAchievementsState achievementsClient not initialized");

            this.nativeCall("onGoogleGameSocialRequestAchievementsStateError", new RuntimeException("achievementsClient not initialized"));

            return;
        }

        m_achievementsClient.load(true)
            .addOnSuccessListener(_achievementsData -> {
                AchievementBuffer achievementBuffer = _achievementsData.get();

                if (achievementBuffer == null) {
                    this.logError("[ERROR] requestAchievementsState achievementBuffer null");

                    this.nativeCall("onGoogleGameSocialRequestAchievementsStateError", new RuntimeException("achievementBuffer null"));

                    return;
                }

                try {
                    Map<String, MengineGoogleGameSocialAchievement> cachedAchievements = new HashMap<>();

                    int count = achievementBuffer.getCount();

                    for (int index = 0; index < count; ++index) {
                        Achievement achievement = achievementBuffer.get(index).freeze();

                        MengineGoogleGameSocialAchievement achievementInfo = new MengineGoogleGameSocialAchievement(achievement);

                        String id = achievementInfo.getId();

                        cachedAchievements.put(id, achievementInfo);
                    }

                    JSONObject achievementsJSON = new JSONObject();

                    for (Map.Entry<String, MengineGoogleGameSocialAchievement> entry : cachedAchievements.entrySet()) {
                        String id = entry.getKey();
                        MengineGoogleGameSocialAchievement achievementInfo = entry.getValue();

                        JSONObject achievementJSON = achievementInfo.toJSONObject();

                        achievementsJSON.put(id, achievementJSON);
                    }

                    this.logInfo("requestAchievementsState success %s", achievementsJSON);

                    this.nativeCall("onGoogleGameSocialRequestAchievementsStateSuccessful", achievementsJSON);
                } catch (JSONException exception) {
                    this.logException(exception, Map.of(
                        "method", "requestAchievementsState"
                    ));

                    this.nativeCall("onGoogleGameSocialRequestAchievementsStateError", exception);
                } catch (RuntimeException exception) {
                    this.logException(exception, Map.of(
                        "method", "requestAchievementsState"
                    ));

                    this.nativeCall("onGoogleGameSocialRequestAchievementsStateError", exception);
                } finally {
                    achievementBuffer.release();
                }
            }).addOnFailureListener(_e -> {
                this.logTaskException(_e, Map.of(
                    "method", "requestAchievementsState"
                ));

                this.nativeCall("onGoogleGameSocialRequestAchievementsStateError", _e);
            }).addOnCanceledListener(() -> {
                this.logInfo("requestAchievementsState canceled");

                this.nativeCall("onGoogleGameSocialRequestAchievementsStateCanceled");
            });
    }

    public void showAchievements() {
        if (MengineNetwork.isNetworkAvailable() == false) {
            this.logInfo("showAchievements network not available");

            this.nativeCall("onGoogleGameSocialShowAchievementError", new RuntimeException("network not available"));

            return;
        }

        if (m_isAuthenticated == false) {
            this.logInfo("showAchievements not authenticated");

            this.nativeCall("onGoogleGameSocialShowAchievementError", new RuntimeException("not authenticated"));

            return;
        }

        if (m_achievementsClient == null) {
            this.logError("[ERROR] showAchievements achievementsClient not initialized");

            this.nativeCall("onGoogleGameSocialShowAchievementError", new RuntimeException("achievementsClient not initialized"));

            return;
        }

        this.logInfo("showAchievements");

        m_achievementsClient.getAchievementsIntent()
            .addOnSuccessListener(_intent -> {
                this.logInfo("get achievements success");

                if (m_achievementLauncher != null) {
                    m_achievementLauncher.launch(_intent);
                } else {
                    this.logError("[ERROR] showAchievements achievementLauncher not available");
                }
            }).addOnFailureListener(_e -> {
                this.logTaskException(_e, Map.of(
                    "method", "showAchievements"
                ));

                this.nativeCall("onGoogleGameSocialShowAchievementError", _e);
            }).addOnCanceledListener(() -> {
                this.logInfo("get achievements canceled");

                this.nativeCall("onGoogleGameSocialShowAchievementCanceled");
            });
    }

    public void unlockAchievement(String _achievementId) {
        if (m_isAuthenticated == false) {
            this.logInfo("unlockAchievement achievementId: %s not authenticated"
                , _achievementId
            );

            this.nativeCall("onGoogleGameSocialUnlockAchievementError", _achievementId, new RuntimeException("not authenticated"));

            return;
        }

        if (m_achievementsClient == null) {
            this.logError("[ERROR] unlockAchievement achievementsClient not initialized");

            this.nativeCall("onGoogleGameSocialUnlockAchievementError", _achievementId, new RuntimeException("achievementsClient not initialized"));

            return;
        }

        this.logInfo("unlockAchievement achievementId: %s"
            , _achievementId
        );

        m_achievementsClient.unlock(_achievementId);
    }

    public void incrementAchievement(String _achievementId, int _numSteps) {
        if (m_isAuthenticated == false) {
            this.logInfo("incrementAchievement achievementId: %s numSteps: %d not authenticated"
                , _achievementId
                , _numSteps
            );

            this.nativeCall("onGoogleGameSocialIncrementAchievementError", _achievementId, _numSteps, new RuntimeException("not authenticated"));

            return;
        }

        if (m_achievementsClient == null) {
            this.logError("[ERROR] incrementAchievement achievementsClient not initialized");

            this.nativeCall("onGoogleGameSocialIncrementAchievementError", _achievementId, _numSteps, new RuntimeException("achievementsClient not initialized"));

            return;
        }

        this.logInfo("incrementAchievement achievementId: %s numSteps: %d"
            , _achievementId
            , _numSteps
        );

        m_achievementsClient.increment(_achievementId, _numSteps);
    }

    public void revealAchievement(String _achievementId) {
        if (m_isAuthenticated == false) {
            this.logInfo("revealAchievement achievementId: %s not authenticated"
                , _achievementId
            );

            this.nativeCall("onGoogleGameSocialRevealAchievementError", _achievementId, new RuntimeException("not authenticated"));

            return;
        }

        if (m_achievementsClient == null) {
            this.logError("[ERROR] revealAchievement achievementsClient not initialized");

            this.nativeCall("onGoogleGameSocialRevealAchievementError", _achievementId, new RuntimeException("achievementsClient not initialized"));

            return;
        }

        this.logInfo("revealAchievement achievementId: %s "
            , _achievementId
        );

        m_achievementsClient.reveal(_achievementId);
    }

    public void submitLeaderboardScore(String _leaderboardId, long _score) {
        if (m_isAuthenticated == false) {
            this.logInfo("submitLeaderboardScore leaderboardId: %s score: %d not authenticated"
                , _leaderboardId
                , _score
            );

            this.nativeCall("onGoogleGameSocialLeaderboardScoreError", _leaderboardId, _score, new RuntimeException("not authenticated"));

            return;
        }

        if (m_leaderboardsClient == null) {
            this.logError("[ERROR] submitLeaderboardScore leaderboardsClient not initialized");

            this.nativeCall("onGoogleGameSocialLeaderboardScoreError", _leaderboardId, _score, new RuntimeException("leaderboardsClient not initialized"));

            return;
        }

        this.logInfo("submitLeaderboardScore leaderboardId: %s score: %d"
            , _leaderboardId
            , _score
        );

        m_leaderboardsClient.submitScore(_leaderboardId, _score);
    }

    public void showLeaderboard(String _leaderboardId) {
        if (m_isAuthenticated == false) {
            this.logInfo("showLeaderboard leaderboardId: %s not authenticated"
                , _leaderboardId
            );

            this.nativeCall("onGoogleGameSocialShowLeaderboardError", _leaderboardId, new RuntimeException("not authenticated"));

            return;
        }

        if (m_leaderboardsClient == null) {
            this.logError("[ERROR] showLeaderboard leaderboardsClient not initialized");

            this.nativeCall("onGoogleGameSocialShowLeaderboardError", _leaderboardId, new RuntimeException("leaderboardsClient not initialized"));

            return;
        }

        this.logInfo("showLeaderboard: %s"
            , _leaderboardId
        );

        m_leaderboardsClient.getLeaderboardIntent(_leaderboardId)
            .addOnSuccessListener(_intent -> {
                this.logInfo("showLeaderboard complete leaderboardId: %s"
                    , _leaderboardId
                );

                if (m_leaderboardLauncher != null) {
                    m_leaderboardLauncher.launch(_intent);
                } else {
                    this.logError("[ERROR] showLeaderboard leaderboardLauncher not available");
                }
            }).addOnFailureListener(_e -> {
                this.logTaskException(_e, Map.of(
                    "method", "showLeaderboard",
                    "leaderboardId", _leaderboardId
                ));

                this.nativeCall("onGoogleGameSocialShowLeaderboardError", _leaderboardId, _e);
            }).addOnCanceledListener(() -> {
                this.logInfo("showLeaderboard canceled leaderboardId: %s"
                    , _leaderboardId
                );

                this.nativeCall("onGoogleGameSocialShowLeaderboardCanceled", _leaderboardId);
            });
    }

    public void incrementEvent(String _eventId, int _value) {
        if (m_isAuthenticated == false) {
            this.logInfo("incrementEvent eventId: %s value: %d not authenticated"
                , _eventId
                , _value
            );

            this.nativeCall("onGoogleGameSocialIncrementEventError", _eventId, _value, new RuntimeException("not authenticated"));

            return;
        }

        if (m_eventsClient == null) {
            this.logError("[ERROR] incrementEvent eventsClient not initialized");

            this.nativeCall("onGoogleGameSocialIncrementEventError", _eventId, _value, new RuntimeException("eventsClient not initialized"));

            return;
        }

        this.logInfo("incrementEvent: %s value: %d"
            , _eventId
            , _value
        );

        m_eventsClient.increment(_eventId, _value);

        this.nativeCall("onGoogleGameSocialIncrementEventSuccess", _eventId, _value);
    }
}
