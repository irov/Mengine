package org.Mengine.Plugin.GoogleGameSocial;

import android.app.Activity;
import android.os.ParcelFileDescriptor;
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
import com.google.android.gms.games.snapshot.SnapshotMetadata;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

import org.Mengine.Base.MengineNetwork;
import org.Mengine.Base.MengineOperation;
import org.Mengine.Base.MengineUtils;

import java.io.FileDescriptor;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;

abstract class MengineGoogleGameSocialSavedGameOperation extends MengineOperation<MengineGoogleGameSocialSavedGameOperation.Result> {
    enum ESavedGameStatus {
        OK("ok"),
        CHANGED("changed"),
        OFFLINE("offline"),
        SIGNED_OUT("signed_out"),
        ACCOUNT_CHANGED("account_changed"),
        ERROR("error");

        private final String m_scriptStatus;

        ESavedGameStatus(String _scriptStatus) {
            m_scriptStatus = _scriptStatus;
        }

        String getScriptStatus() {
            return m_scriptStatus;
        }
    }

    record Result(ESavedGameStatus status, String player, String fingerprint, List<String> saves) {
        Result(ESavedGameStatus _status, String _player) {
            this(_status, _player, "", List.of());
        }
    }

    private final MengineGoogleGameSocialPlugin m_plugin;
    private final int m_requestId;
    private final String m_slot;
    private final String m_owner;
    private final boolean m_ownerOptional;

    private PlayersClient m_players;
    private SnapshotsClient m_snapshots;

    protected MengineGoogleGameSocialSavedGameOperation(String _operation, MengineGoogleGameSocialPlugin _plugin, int _requestId, String _slot, String _owner, boolean _ownerOptional) {
        super("%s %s", _operation, _slot);

        m_plugin = _plugin;
        m_requestId = _requestId;
        m_slot = _slot;
        m_owner = _owner;
        m_ownerOptional = _ownerOptional;
    }

    final int getRequestId() {
        return m_requestId;
    }

    final void start(Activity _activity) {
        m_players = PlayGames.getPlayersClient(_activity);
        m_snapshots = PlayGames.getSnapshotsClient(_activity);

        Thread worker = MengineUtils.performOnNewThread(this::run, "PlayGamesSave");

        if (worker == null) {
            this.fail(ESavedGameStatus.ERROR);
        }
    }

    private synchronized void finish(Result _result) {
        if (this.isCompleted() == true) {
            return;
        }

        this.complete(_result);
    }

    final void fail(ESavedGameStatus _status) {
        Result failure = new Result(_status, "");

        this.finish(failure);
    }

    @Override
    protected final void onComplete(Result _result) {
        m_plugin.onSavedGameComplete(this, m_requestId, _result);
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
            if (error instanceof CancellationException) {
                if (this.isCompleted() == true) {
                    return;
                }
            }

            this.handleFailure("savedGame", error);

            result = new Result(ESavedGameStatus.ERROR, "");
        }

        // Keep the result cancellable until the main thread handles it.
        Result completed = result;

        MengineUtils.performOnMainThread(() -> {
            this.finish(completed);
        });
    }

    private void handleFailure(String _method, Exception _error) {
        if (_error instanceof InterruptedException) {
            Thread thread = Thread.currentThread();

            thread.interrupt();
        }

        m_plugin.logException(_error, Map.of(
            "method", _method,
            "slot", m_slot
        ));
    }

    protected final <T> T awaitTask(Supplier<Task<T>> _start) throws ExecutionException, InterruptedException {
        Task<T> task;

        // Serialize submission with cancellation, never wait for Play Games under the lock.
        synchronized (this) {
            if (this.isCompleted() == true) {
                throw new CancellationException();
            }

            task = _start.get();
        }

        T result = Tasks.await(task);

        return result;
    }

    private String getCurrentPlayerId() throws ExecutionException, InterruptedException {
        String player = this.awaitTask(m_players::getCurrentPlayerId);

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

    private boolean matchesOwner(String _player) {
        if (m_owner.isEmpty() == true) {
            return m_ownerOptional;
        }

        if (m_owner.equals(_player) == false) {
            return false;
        }

        return true;
    }

    protected abstract Result execute(String _player) throws ExecutionException, InterruptedException, IOException, NoSuchAlgorithmException;

    protected final Result checkCurrentPlayer(String _player) throws ExecutionException, InterruptedException {
        String current = this.getCurrentPlayerId();

        if (this.isCompleted() == true) {
            Result failure = new Result(ESavedGameStatus.ERROR, "");

            return failure;
        }

        if (_player.equals(current) == false) {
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

    protected static void checkMetadata(@Nullable SnapshotMetadata _metadata) throws IOException {
        if (_metadata == null) {
            throw new IOException("Play Games returned no snapshot metadata");
        }

        String id = _metadata.getSnapshotId();

        if (TextUtils.isEmpty(id) == true) {
            throw new IOException("Play Games returned no snapshot ID");
        }
    }

    @Nullable
    private static ParcelFileDescriptor getOpenDescriptor(@Nullable SnapshotContents _contents) {
        // Play Games returns null after commitAndClose consumes the snapshot.
        if (_contents == null) {
            return null;
        }

        if (_contents.isClosed() == true) {
            return null;
        }

        ParcelFileDescriptor descriptor = _contents.getParcelFileDescriptor();

        if (descriptor == null) {
            return null;
        }

        FileDescriptor fileDescriptor = descriptor.getFileDescriptor();

        if (fileDescriptor.valid() == false) {
            return null;
        }

        return descriptor;
    }

    protected static void checkContents(@Nullable SnapshotContents _contents) throws IOException {
        if (MengineGoogleGameSocialSavedGameOperation.getOpenDescriptor(_contents) == null) {
            throw new IOException("Play Games returned unavailable snapshot contents");
        }
    }

    protected final class OpenedSnapshots implements AutoCloseable {
        private final List<Snapshot> m_copies;
        @Nullable
        private final SnapshotConflict m_conflict;

        // Only SNAPSHOT_NOT_FOUND confirms that the slot is empty.
        private OpenedSnapshots() {
            m_copies = List.of();
            m_conflict = null;
        }

        OpenedSnapshots(@Nullable DataOrConflict<Snapshot> _opened) throws IOException {
            if (_opened == null) {
                throw new IOException("Play Games returned no snapshot result");
            }

            if (_opened.isConflict() == true) {
                m_conflict = _opened.getConflict();

                Snapshot current = m_conflict.getSnapshot();
                Snapshot other = m_conflict.getConflictingSnapshot();

                m_copies = Arrays.asList(current, other);
            } else {
                m_conflict = null;

                Snapshot snapshot = _opened.getData();

                m_copies = Arrays.asList(snapshot);
            }

            // Validate all copies before confirming a resolution or deleting any of them.
            try {
                if (MengineGoogleGameSocialSavedGameOperation.this.isCompleted() == true) {
                    throw new CancellationException();
                }

                if (m_conflict != null) {
                    String conflictId = m_conflict.getConflictId();

                    if (TextUtils.isEmpty(conflictId) == true) {
                        throw new IOException("Play Games returned no conflict ID");
                    }
                }

                for (Snapshot snapshot : m_copies) {
                    if (snapshot == null) {
                        throw new IOException("Play Games returned no snapshot data");
                    }

                    SnapshotMetadata metadata = snapshot.getMetadata();

                    MengineGoogleGameSocialSavedGameOperation.checkMetadata(metadata);

                    SnapshotContents contents = snapshot.getSnapshotContents();

                    MengineGoogleGameSocialSavedGameOperation.checkContents(contents);
                }
            } catch (IOException | CancellationException error) {
                this.close();

                throw error;
            }
        }

        List<Snapshot> getCopies() {
            return m_copies;
        }

        @Nullable
        SnapshotConflict getConflict() {
            return m_conflict;
        }

        private void closeDescriptor(@Nullable SnapshotContents _contents) {
            ParcelFileDescriptor descriptor = MengineGoogleGameSocialSavedGameOperation.getOpenDescriptor(_contents);

            if (descriptor == null) {
                return;
            }

            try {
                descriptor.close();
            } catch (IOException error) {
                MengineGoogleGameSocialSavedGameOperation.this.handleFailure("closeDescriptor", error);
            }
        }

        @Override
        public void close() {
            for (Snapshot snapshot : m_copies) {
                if (snapshot == null) {
                    continue;
                }

                SnapshotContents contents = snapshot.getSnapshotContents();

                if (MengineGoogleGameSocialSavedGameOperation.getOpenDescriptor(contents) == null) {
                    continue;
                }

                try {
                    Task<Void> closing = m_snapshots.discardAndClose(snapshot);

                    Tasks.await(closing);
                } catch (ExecutionException | CancellationException error) {
                    // The SDK can reject a discard before taking ownership of the file.
                    this.closeDescriptor(contents);

                    MengineGoogleGameSocialSavedGameOperation.this.handleFailure("closeSnapshots", error);
                } catch (InterruptedException error) {
                    MengineGoogleGameSocialSavedGameOperation.this.handleFailure("closeSnapshots", error);
                }
            }

            if (m_conflict == null) {
                return;
            }

            // The resolution buffer is separate from both discarded snapshots.
            SnapshotContents resolution = m_conflict.getResolutionSnapshotContents();

            this.closeDescriptor(resolution);
        }
    }

    protected final OpenedSnapshots openSnapshots(boolean _create) throws ExecutionException, InterruptedException, IOException {
        DataOrConflict<Snapshot> opened;
        try {
            opened = this.awaitTask(() -> {
                Task<DataOrConflict<Snapshot>> opening = m_snapshots.open(m_slot, _create, SnapshotsClient.RESOLUTION_POLICY_MANUAL);

                return opening;
            });
        } catch (ExecutionException error) {
            if (MengineGoogleGameSocialSavedGameOperation.isMissing(error) == false) {
                throw error;
            }

            OpenedSnapshots missing = new OpenedSnapshots();

            return missing;
        }

        OpenedSnapshots snapshots = new OpenedSnapshots(opened);

        return snapshots;
    }

    protected static SortedMap<String, byte[]> readContents(List<Snapshot> _snapshots) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        SortedMap<String, byte[]> saves = new TreeMap<>();

        for (Snapshot snapshot : _snapshots) {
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

    protected static String getFingerprint(SortedMap<String, byte[]> _contents) {
        Set<String> hashes = _contents.keySet();
        String fingerprint = String.join(",", hashes);

        return fingerprint;
    }

    protected static boolean isMissing(ExecutionException _error) {
        Throwable cause = _error.getCause();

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
