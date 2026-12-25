package org.Mengine.Plugin.GoogleGameSocial;

import androidx.annotation.Nullable;

import com.google.android.gms.games.SnapshotsClient;
import com.google.android.gms.games.SnapshotsClient.DataOrConflict;
import com.google.android.gms.games.SnapshotsClient.SnapshotConflict;
import com.google.android.gms.games.snapshot.Snapshot;
import com.google.android.gms.games.snapshot.SnapshotContents;
import com.google.android.gms.games.snapshot.SnapshotMetadata;
import com.google.android.gms.games.snapshot.SnapshotMetadataChange;
import com.google.android.gms.tasks.Task;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.SortedMap;
import java.util.concurrent.ExecutionException;

final class MengineGoogleGameSocialWriteSavedGame extends MengineGoogleGameSocialSavedGameOperation {
    private final String m_expectedFingerprint;
    private final String m_payload;

    MengineGoogleGameSocialWriteSavedGame(MengineGoogleGameSocialPlugin _plugin, int _requestId, String _slot, String _owner, String _expectedFingerprint, String _payload) {
        super("writeSavedGame", _plugin, _requestId, _slot, _owner, false);

        m_expectedFingerprint = _expectedFingerprint;
        m_payload = _payload;
    }

    @Override
    protected Result execute(String _player) throws ExecutionException, InterruptedException, IOException, NoSuchAlgorithmException {
        boolean create = m_expectedFingerprint.isEmpty();

        try (OpenedSnapshots opened = this.openSnapshots(create)) {
            List<Snapshot> snapshots = opened.getCopies();

            if (snapshots.isEmpty() == true) {
                Result missing = new Result(ESavedGameStatus.CHANGED, _player);

                return missing;
            }

            SortedMap<String, byte[]> current = MengineGoogleGameSocialSavedGameOperation.readContents(snapshots);
            String fingerprint = MengineGoogleGameSocialSavedGameOperation.getFingerprint(current);

            if (m_expectedFingerprint.equals(fingerprint) == false) {
                Result changed = new Result(ESavedGameStatus.CHANGED, _player);

                return changed;
            }

            Result accountError = this.checkCurrentPlayer(_player);

            if (accountError != null) {
                return accountError;
            }

            SnapshotConflict conflict = opened.getConflict();
            Snapshot snapshot = snapshots.get(0);
            Result saved = this.write(_player, snapshot, conflict);

            return saved;
        }
    }

    private Result write(String _player, Snapshot _snapshot, @Nullable SnapshotConflict _conflict) throws ExecutionException, InterruptedException, IOException {
        SnapshotsClient client = this.getSnapshotsClient();
        SnapshotContents contents = _conflict == null ? _snapshot.getSnapshotContents() : _conflict.getResolutionSnapshotContents();

        MengineGoogleGameSocialSavedGameOperation.checkContents(contents);

        byte[] bytes = m_payload.getBytes(StandardCharsets.UTF_8);

        if (contents.writeBytes(bytes) == false) {
            Result failure = new Result(ESavedGameStatus.ERROR, "");

            return failure;
        }

        if (_conflict == null) {
            SnapshotMetadata committed = this.awaitTask(() -> {
                Task<SnapshotMetadata> committing = client.commitAndClose(_snapshot, SnapshotMetadataChange.EMPTY_CHANGE);

                return committing;
            });

            MengineGoogleGameSocialSavedGameOperation.checkMetadata(committed);

            Result saved = new Result(ESavedGameStatus.OK, _player);

            return saved;
        }

        SnapshotMetadata metadata = _snapshot.getMetadata();
        String snapshotId = metadata.getSnapshotId();
        String conflictId = _conflict.getConflictId();

        DataOrConflict<Snapshot> resolved = this.awaitTask(() -> {
            Task<DataOrConflict<Snapshot>> resolving = client.resolveConflict(conflictId, snapshotId, SnapshotMetadataChange.EMPTY_CHANGE, contents);

            return resolving;
        });

        try (OpenedSnapshots opened = new OpenedSnapshots(resolved)) {
            ESavedGameStatus status = opened.getConflict() == null ? ESavedGameStatus.OK : ESavedGameStatus.CHANGED;
            Result saved = new Result(status, _player);

            return saved;
        }
    }
}
