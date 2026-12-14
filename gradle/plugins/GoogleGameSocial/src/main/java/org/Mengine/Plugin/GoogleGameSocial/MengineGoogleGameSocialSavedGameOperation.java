package org.Mengine.Plugin.GoogleGameSocial;

import android.app.Activity;
import android.text.TextUtils;
import android.util.Base64;

import androidx.annotation.Nullable;

import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.games.GamesClientStatusCodes;
import com.google.android.gms.games.PlayGames;
import com.google.android.gms.games.PlayersClient;
import com.google.android.gms.games.SnapshotsClient;
import com.google.android.gms.games.SnapshotsClient.DataOrConflict;
import com.google.android.gms.games.SnapshotsClient.SnapshotConflict;
import com.google.android.gms.games.snapshot.Snapshot;
import com.google.android.gms.games.snapshot.SnapshotContents;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

import org.Mengine.Base.MengineNetwork;
import org.Mengine.Base.MengineOperation;
import org.Mengine.Base.MengineUtils;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;

abstract class MengineGoogleGameSocialSavedGameOperation extends MengineOperation<MengineGoogleGameSocialSavedGameOperation.Result> {
    enum ESavedGameStatus {
        OK("ok"),
        CHANGED("changed"),
        OFFLINE("offline"),
        SIGNED_OUT("signed_out"),
        ACCOUNT_CHANGED("account_changed"),
        ERROR("error");

        private final String m_scriptStatus;

        ESavedGameStatus(String scriptStatus) {
            m_scriptStatus = scriptStatus;
        }

        String getScriptStatus() {
            return m_scriptStatus;
        }
    }

    record Result(ESavedGameStatus status, String player, String fingerprint, List<String> saves) {
        Result(ESavedGameStatus status, String player) {
            this(status, player, "", List.of());
        }
    }

    private final MengineGoogleGameSocialPlugin m_plugin;
    private final int m_requestId;
    private final String m_slot;
    private final String m_owner;
    private final boolean m_ownerOptional;

    private PlayersClient m_players;
    private SnapshotsClient m_snapshots;

    protected MengineGoogleGameSocialSavedGameOperation(String operation, MengineGoogleGameSocialPlugin plugin, int requestId, String slot, String owner, boolean ownerOptional) {
        super("%s %s", operation, slot);

        m_plugin = plugin;
        m_requestId = requestId;
        m_slot = slot;
        m_owner = owner;
        m_ownerOptional = ownerOptional;
    }

    final void start(Activity activity) {
        m_players = PlayGames.getPlayersClient(activity);
        m_snapshots = PlayGames.getSnapshotsClient(activity);

        Thread worker = MengineUtils.performOnNewThread(this::run, "PlayGamesSave");

        if (worker == null) {
            this.fail(ESavedGameStatus.ERROR);
        }
    }

    final void fail(ESavedGameStatus status) {
        Result failure = new Result(status, "");

        this.complete(failure);
    }

    @Override
    protected final void onComplete(Result result) {
        m_plugin.onSavedGameComplete(this, m_requestId, result);
    }

    private void run() {
        Result result;

        try {
            result = this.executeForCurrentPlayer();
        } catch (ExecutionException error) {
            Throwable cause = error.getCause();
            ESavedGameStatus status = m_plugin.savedGameError(cause);

            result = new Result(status, "");
        } catch (CancellationException | InterruptedException | IOException | NoSuchAlgorithmException error) {
            this.handleFailure("savedGame", error);

            result = new Result(ESavedGameStatus.ERROR, "");
        }

        Result completed = result;

        MengineUtils.performOnMainThread(() -> {
            if (this.isCompleted() == false) {
                this.complete(completed);
            }
        });
    }

    private void handleFailure(String method, Exception error) {
        if (error instanceof InterruptedException) {
            Thread thread = Thread.currentThread();

            thread.interrupt();
        }

        m_plugin.logException(error, Map.of(
            "method", method,
            "slot", m_slot
        ));
    }

    private String getCurrentPlayerId() throws ExecutionException, InterruptedException {
        Task<String> account = m_players.getCurrentPlayerId();
        String player = Tasks.await(account);

        return player;
    }

    private Result executeForCurrentPlayer() throws ExecutionException, InterruptedException, IOException, NoSuchAlgorithmException {
        String player = this.getCurrentPlayerId();

        if (TextUtils.isEmpty(player) == true) {
            Result failure = new Result(ESavedGameStatus.SIGNED_OUT, "");

            return failure;
        }

        if (this.matchesOwner(player) == false) {
            Result failure = new Result(ESavedGameStatus.ACCOUNT_CHANGED, "");

            return failure;
        }

        Result result = this.execute(player);

        if (result.status() != ESavedGameStatus.OK) {
            return result;
        }

        Result accountError = this.checkCurrentPlayer(player);

        if (accountError != null) {
            return accountError;
        }

        return result;
    }

    private boolean matchesOwner(String player) {
        if (m_owner.isEmpty() == true) {
            return m_ownerOptional;
        }

        if (m_owner.equals(player) == false) {
            return false;
        }

        return true;
    }

    protected abstract Result execute(String player) throws ExecutionException, InterruptedException, IOException, NoSuchAlgorithmException;

    protected final Result checkCurrentPlayer(String player) throws ExecutionException, InterruptedException {
        String current = this.getCurrentPlayerId();

        if (this.isCompleted() == true) {
            Result failure = new Result(ESavedGameStatus.ERROR, "");

            return failure;
        }

        if (player.equals(current) == false) {
            Result failure = new Result(ESavedGameStatus.ACCOUNT_CHANGED, "");

            return failure;
        }

        if (MengineNetwork.isNetworkAvailable() == false) {
            Result failure = new Result(ESavedGameStatus.OFFLINE, "");

            return failure;
        }

        return null;
    }

    protected final SnapshotsClient getSnapshotsClient() {
        return m_snapshots;
    }

    @Nullable
    protected final DataOrConflict<Snapshot> openSnapshot(boolean _create) throws ExecutionException, InterruptedException {
        Task<DataOrConflict<Snapshot>> opening = m_snapshots.open(m_slot, _create, SnapshotsClient.RESOLUTION_POLICY_MANUAL);

        try {
            DataOrConflict<Snapshot> opened = Tasks.await(opening);

            return opened;
        } catch (ExecutionException error) {
            if (MengineGoogleGameSocialSavedGameOperation.isMissing(error) == false) {
                throw error;
            }

            return null;
        }
    }

    protected final OpenedSnapshots openSnapshots(boolean _create) throws ExecutionException, InterruptedException {
        DataOrConflict<Snapshot> opened = this.openSnapshot(_create);

        OpenedSnapshots snapshots = new OpenedSnapshots(opened);

        return snapshots;
    }

    protected final class OpenedSnapshots implements AutoCloseable {
        private final List<Snapshot> m_copies;
        private final SnapshotConflict m_conflict;

        OpenedSnapshots(@Nullable DataOrConflict<Snapshot> opened) {
            if (opened == null) {
                m_copies = List.of();
                m_conflict = null;

                return;
            }

            if (opened.isConflict() == false) {
                Snapshot snapshot = opened.getData();

                m_copies = List.of(snapshot);
                m_conflict = null;

                return;
            }

            m_conflict = opened.getConflict();

            Snapshot current = m_conflict.getSnapshot();
            Snapshot other = m_conflict.getConflictingSnapshot();

            m_copies = List.of(current, other);
        }

        List<Snapshot> getCopies() {
            return m_copies;
        }

        SnapshotConflict getConflict() {
            return m_conflict;
        }

        @Override
        public void close() {
            for (Snapshot snapshot : m_copies) {
                SnapshotContents contents = snapshot.getSnapshotContents();

                if (contents.isClosed() == true) {
                    continue;
                }

                try {
                    Task<Void> closing = m_snapshots.discardAndClose(snapshot);

                    Tasks.await(closing);
                } catch (ExecutionException | CancellationException | InterruptedException error) {
                    // Cleanup must not hide a read failure or skip the other conflict copy.
                    MengineGoogleGameSocialSavedGameOperation.this.handleFailure("closeSnapshots", error);
                }
            }
        }
    }

    protected static SortedMap<String, byte[]> readContents(List<Snapshot> snapshots) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        SortedMap<String, byte[]> saves = new TreeMap<>();

        for (Snapshot snapshot : snapshots) {
            SnapshotContents contents = snapshot.getSnapshotContents();
            byte[] data = contents.readFully();

            if (data.length == 0) {
                continue;
            }

            byte[] hash = digest.digest(data);
            String key = Base64.encodeToString(hash, Base64.NO_WRAP);

            saves.put(key, data);
        }

        return saves;
    }

    protected static String getFingerprint(SortedMap<String, byte[]> contents) {
        Set<String> hashes = contents.keySet();
        String fingerprint = String.join(",", hashes);

        return fingerprint;
    }

    protected static boolean isMissing(ExecutionException error) {
        Throwable cause = error.getCause();

        if ((cause instanceof ApiException) == false) {
            return false;
        }

        ApiException apiError = (ApiException) cause;

        if (apiError.getStatusCode() != GamesClientStatusCodes.SNAPSHOT_NOT_FOUND) {
            return false;
        }

        return true;
    }
}
