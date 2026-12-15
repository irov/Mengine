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

    MengineGoogleGameSocialWriteSavedGame(MengineGoogleGameSocialPlugin plugin, int requestId, String slot, String owner, String expectedFingerprint, String payload) {
        super("writeSavedGame", plugin, requestId, slot, owner, false);

        m_expectedFingerprint = expectedFingerprint;
        m_payload = payload;
    }

    @Override
    protected Result execute(String player) throws ExecutionException, InterruptedException, IOException, NoSuchAlgorithmException {
        boolean create = m_expectedFingerprint.isEmpty();

        try (OpenedSnapshots opened = this.openSnapshots(create)) {
            List<Snapshot> snapshots = opened.getCopies();

            if (snapshots.isEmpty() == true) {
                Result missing = new Result(ESavedGameStatus.CHANGED, player);

                return missing;
            }

            SortedMap<String, byte[]> current = MengineGoogleGameSocialSavedGameOperation.readContents(snapshots);
            String fingerprint = MengineGoogleGameSocialSavedGameOperation.getFingerprint(current);

            if (m_expectedFingerprint.equals(fingerprint) == false) {
                Result changed = new Result(ESavedGameStatus.CHANGED, player);

                return changed;
            }

            Result accountError = this.checkCurrentPlayer(player);

            if (accountError != null) {
                return accountError;
            }

            SnapshotConflict conflict = opened.getConflict();
            Snapshot snapshot = snapshots.get(0);
            Result saved = this.write(player, snapshot, conflict);

            return saved;
        }
    }

    private Result write(String player, Snapshot snapshot, @Nullable SnapshotConflict conflict) throws ExecutionException, InterruptedException, IOException {
        SnapshotsClient client = this.getSnapshotsClient();
        SnapshotContents contents = conflict == null ? snapshot.getSnapshotContents() : conflict.getResolutionSnapshotContents();

        MengineGoogleGameSocialSavedGameOperation.checkContents(contents);

        byte[] bytes = m_payload.getBytes(StandardCharsets.UTF_8);

        if (contents.writeBytes(bytes) == false) {
            Result failure = new Result(ESavedGameStatus.ERROR, "");

            return failure;
        }

        if (conflict == null) {
            SnapshotMetadata committed = this.awaitTask(() -> {
                Task<SnapshotMetadata> committing = client.commitAndClose(snapshot, SnapshotMetadataChange.EMPTY_CHANGE);

                return committing;
            });

            MengineGoogleGameSocialSavedGameOperation.checkMetadata(committed);

            Result saved = new Result(ESavedGameStatus.OK, player);

            return saved;
        }

        SnapshotMetadata metadata = snapshot.getMetadata();
        String snapshotId = metadata.getSnapshotId();
        String conflictId = conflict.getConflictId();

        DataOrConflict<Snapshot> resolved = this.awaitTask(() -> {
            Task<DataOrConflict<Snapshot>> resolving = client.resolveConflict(conflictId, snapshotId, SnapshotMetadataChange.EMPTY_CHANGE, contents);

            return resolving;
        });

        try (OpenedSnapshots opened = new OpenedSnapshots(resolved)) {
            ESavedGameStatus status = opened.getConflict() == null ? ESavedGameStatus.OK : ESavedGameStatus.CHANGED;
            Result saved = new Result(status, player);

            return saved;
        }
    }
}
