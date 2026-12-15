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

    private static final Consumer<Boolean> IGNORE_SIGN_IN_RESULT = authenticated -> {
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
    public boolean onAvailable(@NonNull MengineApplication application) {
        if (MengineGoogleServicePlugin.isGooglePlayServicesAvailable(application) == false) {
            return false;
        }

        return true;
    }

    @Override
    public void onAppCreate(@NonNull MengineApplication application) throws MengineServiceInvalidInitializeException {
        PlayGamesSdk.initialize(application);
    }

    @Override
    public void onCreate(@NonNull MengineActivity activity, Bundle savedInstanceState) throws MengineServiceInvalidInitializeException {
        ActivityResultLauncher<Intent> achievementLauncher = activity.registerForActivityResultIntent(result -> {
            if (result.getResultCode() != Activity.RESULT_OK) {
                this.logInfo("achievementLauncher onActivityResult resultCode: %d"
                    , result.getResultCode()
                );

                this.nativeCall("onGoogleGameSocialShowAchievementCanceled");

                return;
            }

            Intent data = result.getData();

            this.logInfo("achievementLauncher onActivityResult intent: %s"
                , data
            );

            this.nativeCall("onGoogleGameSocialShowAchievementSuccess");
        });

        m_achievementLauncher = achievementLauncher;

        ActivityResultLauncher<Intent> leaderboardLauncher = activity.registerForActivityResultIntent(result -> {
            if (result.getResultCode() != Activity.RESULT_OK) {
                this.logInfo("leaderboardLauncher onActivityResult resultCode: %d"
                    , result.getResultCode()
                );

                this.nativeCall("onGoogleGameSocialShowLeaderboardCanceled");

                return;
            }

            Intent data = result.getData();

            this.logInfo("leaderboardLauncher onActivityResult intent: %s"
                , data
            );

            this.nativeCall("onGoogleGameSocialShowLeaderboardSuccess");
        });

        m_leaderboardLauncher = leaderboardLauncher;

        ActivityResultLauncher<IntentSenderRequest> gamesResolutionLauncher = activity.registerForActivityResultIntentSender(result -> {
            if (result.getResultCode() != Activity.RESULT_OK) {
                this.logInfo("gamesResolutionLauncher onActivityResult resultCode: %d",
                    result.getResultCode()
                );

                m_signIn.accept(false);

                return;
            }

            Intent data = result.getData();

            this.logInfo("gamesResolutionLauncher onActivityResult intent: %s",
                data
            );

            this.signInSilently(m_signIn);
        });

        m_gamesResolutionLauncher = gamesResolutionLauncher;

        m_gamesSignInClient = PlayGames.getGamesSignInClient(activity);
        m_achievementsClient = PlayGames.getAchievementsClient(activity);
        m_leaderboardsClient = PlayGames.getLeaderboardsClient(activity);
        m_eventsClient = PlayGames.getEventsClient(activity);
    }

    @Override
    public void onDestroy(@NonNull MengineActivity activity) {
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
    public void onResume(@NonNull MengineActivity activity) {
        this.signInSilently(MengineGoogleGameSocialPlugin.IGNORE_SIGN_IN_RESULT);
    }

    public boolean isAuthenticated() {
        return m_isAuthenticated;
    }

    public void requestServerAuthCode(int requestId) {
        if (m_gamesSignInClient == null) {
            this.logError("[ERROR] requestServerAuthCode gamesSignInClient not initialized");

            this.nativeCallServerAuthCodeError(requestId, new RuntimeException("gamesSignInClient not initialized"));

            return;
        }

        String serverClientId = this.getResourceString(METADATA_SERVER_CLIENT_ID);

        if (serverClientId.isEmpty() == true) {
            this.logError("[ERROR] requestServerAuthCode server client id is empty");

            this.nativeCallServerAuthCodeError(requestId, new RuntimeException("server client id is empty"));

            return;
        }

        this.logInfo("requestServerAuthCode");

        m_gamesSignInClient.requestServerSideAccess(serverClientId, false).addOnSuccessListener(serverAuthCode -> {
            if (serverAuthCode == null || serverAuthCode.isEmpty() == true) {
                this.logError("[ERROR] requestServerAuthCode returned empty auth code");

                this.nativeCallServerAuthCodeError(requestId, new RuntimeException("empty server auth code"));

                return;
            }

            this.logInfo("requestServerAuthCode success");

            this.nativeCallServerAuthCodeSuccess(requestId, serverAuthCode);
        }).addOnFailureListener(e -> {
            this.logTaskException(e, Map.of(
                "method", "requestServerAuthCode"
            ));

            this.nativeCallServerAuthCodeError(requestId, e);
        }).addOnCanceledListener(() -> {
            this.logInfo("requestServerAuthCode canceled");

            this.nativeCallServerAuthCodeCanceled(requestId);
        });
    }

    private void nativeCallServerAuthCodeSuccess(int requestId, String serverAuthCode) {
        this.nativeCall("onGoogleGameSocialRequestServerAuthCodeSuccess", requestId, serverAuthCode);
    }

    private void nativeCallServerAuthCodeError(int requestId, Exception e) {
        this.nativeCall("onGoogleGameSocialRequestServerAuthCodeError", requestId, e);
    }

    private void nativeCallServerAuthCodeCanceled(int requestId) {
        this.nativeCall("onGoogleGameSocialRequestServerAuthCodeCanceled", requestId);
    }

    private static boolean isConnectionStatusCode(int statusCode) {
        switch (statusCode) {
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

    private void logTaskException(@NonNull Exception e, @NonNull Map<String, Object> attributes) {
        if (e instanceof ApiException apiException) {
            int statusCode = apiException.getStatusCode();

            if (MengineGoogleGameSocialPlugin.isConnectionStatusCode(statusCode) == true) {
                this.logWarning("[WARNING] google game social lost the Google Play services connection status: %d attributes: %s message: %s"
                    , statusCode
                    , attributes
                    , e.getMessage()
                );

                return;
            }
        }

        this.logException(e, attributes);
    }

    private void signInSilently(@NonNull Consumer<Boolean> completion) {
        if (m_isAuthenticated == true) {
            this.logInfo("signInSilently already authenticated");

            completion.accept(true);

            return;
        }

        GamesSignInClient client = m_gamesSignInClient;

        if (client == null) {
            this.logError("[ERROR] signInSilently gamesSignInClient not initialized");

            completion.accept(false);

            return;
        }

        this.logInfo("signInSilently");

        Task<AuthenticationResult> checking = client.isAuthenticated();

        checking.addOnCompleteListener(isAuthenticatedTask -> {
            if (client != m_gamesSignInClient) {
                return;
            }

            boolean isSuccessful = isAuthenticatedTask.isSuccessful();

            if (isSuccessful == false) {
                Exception e = isAuthenticatedTask.getException();

                if (e != null) {
                    this.logTaskException(e, Map.of(
                        "method", "signInSilently"
                    ));
                } else {
                    this.logError("[ERROR] google game social isAuthenticated failed: null exception");
                }

                m_isAuthenticated = false;

                completion.accept(false);

                return;
            }

            AuthenticationResult result = isAuthenticatedTask.getResult();

            if (result.isAuthenticated() == false) {
                this.logInfo("signInSilently not authenticated");

                m_isAuthenticated = false;

                completion.accept(false);

                return;
            }

            this.logInfo("signInSilently isAuthenticated success");

            m_isAuthenticated = true;

            this.activateSemaphore("GoogleGameSocialAuthenticated");

            completion.accept(true);
        });
    }

    public void signInIntent() {
        MengineUtils.performOnMainThread(() -> {
            this.signInIntent(null, MengineGoogleGameSocialPlugin.IGNORE_SIGN_IN_RESULT);
        });
    }

    private void signInIntent(@Nullable MengineOperation<?> owner, @NonNull Consumer<Boolean> completion) {
        if (m_gamesSignInClient == null) {
            this.logError("[ERROR] signInIntent gamesSignInClient not initialized");

            completion.accept(false);

            return;
        }

        if (m_signIn != MengineGoogleGameSocialPlugin.IGNORE_SIGN_IN_RESULT) {
            this.logInfo("signInIntent already in progress");

            completion.accept(false);

            return;
        }

        this.logInfo("signInIntent");

        MengineOperation<Boolean> operation = new MengineOperation<>("Play Games sign in") {
            @Override
            protected void onComplete(Boolean authenticated) {
                m_signIn = MengineGoogleGameSocialPlugin.IGNORE_SIGN_IN_RESULT;

                completion.accept(authenticated);
            }
        };

        m_signIn = operation::complete;

        Task<AuthenticationResult> signingIn = m_gamesSignInClient.signIn();

        signingIn.addOnCompleteListener(task -> {
            if (operation.isCompleted() == true) {
                return;
            }

            if (task.isSuccessful() == false) {
                Exception e = task.getException();

                if (e instanceof ResolvableApiException resolvable) {
                    if (owner != null) {
                        if (owner.isCompleted() == true) {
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

            AuthenticationResult result = task.getResult();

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

    public void readSavedGame(String slot, int requestId, String owner, boolean interactive) {
        MengineGoogleGameSocialReadSavedGame request = new MengineGoogleGameSocialReadSavedGame(this, requestId, slot, owner);

        this.startSavedGame(request, interactive);
    }

    public void writeSavedGame(String slot, int requestId, String owner, String expectedFingerprint, String payload) {
        MengineGoogleGameSocialWriteSavedGame request = new MengineGoogleGameSocialWriteSavedGame(this, requestId, slot, owner, expectedFingerprint, payload);

        this.startSavedGame(request, false);
    }

    public void deleteSavedGame(String slot, int requestId, String owner) {
        MengineGoogleGameSocialDeleteSavedGame request = new MengineGoogleGameSocialDeleteSavedGame(this, requestId, slot, owner);

        this.startSavedGame(request, true);
    }

    public void cancelSavedGame(int requestId) {
        for (MengineGoogleGameSocialSavedGameOperation request : m_savedGameOperations) {
            if (request.getRequestId() != requestId) {
                continue;
            }

            request.fail(ESavedGameStatus.ERROR);

            return;
        }
    }

    private void startSavedGame(MengineGoogleGameSocialSavedGameOperation request, boolean interactive) {
        // The script thread can cancel even before the main thread starts the request.
        m_savedGameOperations.add(request);

        MengineUtils.performOnMainThread(() -> {
            if (request.isCompleted() == true) {
                return;
            }

            if (MengineNetwork.isNetworkAvailable() == false) {
                request.fail(ESavedGameStatus.OFFLINE);

                return;
            }

            MengineActivity activity = this.getMengineActivity();

            if (activity == null) {
                this.logError("[ERROR] startSavedGame Mengine activity not available");

                request.fail(ESavedGameStatus.ERROR);

                return;
            }

            if (interactive == false) {
                request.start(activity);

                return;
            }

            this.signInSilently(authenticated -> {
                if (request.isCompleted() == true) {
                    return;
                }

                if (authenticated == true) {
                    request.start(activity);

                    return;
                }

                this.signInIntent(request, signedIn -> {
                    if (request.isCompleted() == true) {
                        return;
                    }

                    if (signedIn == false) {
                        request.fail(ESavedGameStatus.SIGNED_OUT);

                        return;
                    }

                    request.start(activity);
                });
            });
        });
    }

    void onSavedGameComplete(MengineGoogleGameSocialSavedGameOperation request, int requestId, Result result) {
        m_savedGameOperations.remove(request);

        ESavedGameStatus status = result.status();

        if (status == ESavedGameStatus.SIGNED_OUT) {
            m_isAuthenticated = false;
        }

        String scriptStatus = status.getScriptStatus();
        String player = result.player();
        String fingerprint = result.fingerprint();
        List<String> saves = result.saves();

        this.nativeCall("onGoogleGameSocialSavedGame", requestId, scriptStatus, player, fingerprint, saves);
    }

    ESavedGameStatus savedGameError(Throwable error) {
        if (error instanceof ApiException apiError) {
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
            this.logWarning("[WARNING] savedGame failed offline: %s", error.getMessage());

            return ESavedGameStatus.OFFLINE;
        }

        this.logException(error, Map.of("method", "savedGame"));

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
            .addOnSuccessListener(achievementsData -> {
                AchievementBuffer achievementBuffer = achievementsData.get();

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
            }).addOnFailureListener(e -> {
                this.logTaskException(e, Map.of(
                    "method", "requestAchievementsState"
                ));

                this.nativeCall("onGoogleGameSocialRequestAchievementsStateError", e);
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
            .addOnSuccessListener(intent -> {
                this.logInfo("get achievements success");

                if (m_achievementLauncher != null) {
                    m_achievementLauncher.launch(intent);
                } else {
                    this.logError("[ERROR] showAchievements achievementLauncher not available");
                }
            }).addOnFailureListener(e -> {
                this.logTaskException(e, Map.of(
                    "method", "showAchievements"
                ));

                this.nativeCall("onGoogleGameSocialShowAchievementError", e);
            }).addOnCanceledListener(() -> {
                this.logInfo("get achievements canceled");

                this.nativeCall("onGoogleGameSocialShowAchievementCanceled");
            });
    }

    public void unlockAchievement(String achievementId) {
        if (m_isAuthenticated == false) {
            this.logInfo("unlockAchievement achievementId: %s not authenticated"
                , achievementId
            );

            this.nativeCall("onGoogleGameSocialUnlockAchievementError", achievementId, new RuntimeException("not authenticated"));

            return;
        }

        if (m_achievementsClient == null) {
            this.logError("[ERROR] unlockAchievement achievementsClient not initialized");

            this.nativeCall("onGoogleGameSocialUnlockAchievementError", achievementId, new RuntimeException("achievementsClient not initialized"));

            return;
        }

        this.logInfo("unlockAchievement achievementId: %s"
            , achievementId
        );

        m_achievementsClient.unlock(achievementId);
    }

    public void incrementAchievement(String achievementId, int numSteps) {
        if (m_isAuthenticated == false) {
            this.logInfo("incrementAchievement achievementId: %s numSteps: %d not authenticated"
                , achievementId
                , numSteps
            );

            this.nativeCall("onGoogleGameSocialIncrementAchievementError", achievementId, numSteps, new RuntimeException("not authenticated"));

            return;
        }

        if (m_achievementsClient == null) {
            this.logError("[ERROR] incrementAchievement achievementsClient not initialized");

            this.nativeCall("onGoogleGameSocialIncrementAchievementError", achievementId, numSteps, new RuntimeException("achievementsClient not initialized"));

            return;
        }

        this.logInfo("incrementAchievement achievementId: %s numSteps: %d"
            , achievementId
            , numSteps
        );

        m_achievementsClient.increment(achievementId, numSteps);
    }

    public void revealAchievement(String achievementId) {
        if (m_isAuthenticated == false) {
            this.logInfo("revealAchievement achievementId: %s not authenticated"
                , achievementId
            );

            this.nativeCall("onGoogleGameSocialRevealAchievementError", achievementId, new RuntimeException("not authenticated"));

            return;
        }

        if (m_achievementsClient == null) {
            this.logError("[ERROR] revealAchievement achievementsClient not initialized");

            this.nativeCall("onGoogleGameSocialRevealAchievementError", achievementId, new RuntimeException("achievementsClient not initialized"));

            return;
        }

        this.logInfo("revealAchievement achievementId: %s "
            , achievementId
        );

        m_achievementsClient.reveal(achievementId);
    }

    public void submitLeaderboardScore(String leaderboardId, long score) {
        if (m_isAuthenticated == false) {
            this.logInfo("submitLeaderboardScore leaderboardId: %s score: %d not authenticated"
                , leaderboardId
                , score
            );

            this.nativeCall("onGoogleGameSocialLeaderboardScoreError", leaderboardId, score, new RuntimeException("not authenticated"));

            return;
        }

        if (m_leaderboardsClient == null) {
            this.logError("[ERROR] submitLeaderboardScore leaderboardsClient not initialized");

            this.nativeCall("onGoogleGameSocialLeaderboardScoreError", leaderboardId, score, new RuntimeException("leaderboardsClient not initialized"));

            return;
        }

        this.logInfo("submitLeaderboardScore leaderboardId: %s score: %d"
            , leaderboardId
            , score
        );

        m_leaderboardsClient.submitScore(leaderboardId, score);
    }

    public void showLeaderboard(String leaderboardId) {
        if (m_isAuthenticated == false) {
            this.logInfo("showLeaderboard leaderboardId: %s not authenticated"
                , leaderboardId
            );

            this.nativeCall("onGoogleGameSocialShowLeaderboardError", leaderboardId, new RuntimeException("not authenticated"));

            return;
        }

        if (m_leaderboardsClient == null) {
            this.logError("[ERROR] showLeaderboard leaderboardsClient not initialized");

            this.nativeCall("onGoogleGameSocialShowLeaderboardError", leaderboardId, new RuntimeException("leaderboardsClient not initialized"));

            return;
        }

        this.logInfo("showLeaderboard: %s"
            , leaderboardId
        );

        m_leaderboardsClient.getLeaderboardIntent(leaderboardId)
            .addOnSuccessListener(intent -> {
                this.logInfo("showLeaderboard complete leaderboardId: %s"
                    , leaderboardId
                );

                if (m_leaderboardLauncher != null) {
                    m_leaderboardLauncher.launch(intent);
                } else {
                    this.logError("[ERROR] showLeaderboard leaderboardLauncher not available");
                }
            }).addOnFailureListener(e -> {
                this.logTaskException(e, Map.of(
                    "method", "showLeaderboard",
                    "leaderboardId", leaderboardId
                ));

                this.nativeCall("onGoogleGameSocialShowLeaderboardError", leaderboardId, e);
            }).addOnCanceledListener(() -> {
                this.logInfo("showLeaderboard canceled leaderboardId: %s"
                    , leaderboardId
                );

                this.nativeCall("onGoogleGameSocialShowLeaderboardCanceled", leaderboardId);
            });
    }

    public void incrementEvent(String eventId, int value) {
        if (m_isAuthenticated == false) {
            this.logInfo("incrementEvent eventId: %s value: %d not authenticated"
                , eventId
                , value
            );

            this.nativeCall("onGoogleGameSocialIncrementEventError", eventId, value, new RuntimeException("not authenticated"));

            return;
        }

        if (m_eventsClient == null) {
            this.logError("[ERROR] incrementEvent eventsClient not initialized");

            this.nativeCall("onGoogleGameSocialIncrementEventError", eventId, value, new RuntimeException("eventsClient not initialized"));

            return;
        }

        this.logInfo("incrementEvent: %s value: %d"
            , eventId
            , value
        );

        m_eventsClient.increment(eventId, value);

        this.nativeCall("onGoogleGameSocialIncrementEventSuccess", eventId, value);
    }
}
