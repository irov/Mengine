package org.Mengine.Plugin.GoogleGameSocial;

import com.google.android.gms.games.SnapshotsClient;
import com.google.android.gms.games.snapshot.Snapshot;
import com.google.android.gms.games.snapshot.SnapshotMetadata;
import com.google.android.gms.tasks.Task;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

final class MengineGoogleGameSocialDeleteSavedGame extends MengineGoogleGameSocialSavedGameOperation {
    MengineGoogleGameSocialDeleteSavedGame(MengineGoogleGameSocialPlugin plugin, int requestId, String slot, String owner) {
        super("deleteSavedGame", plugin, requestId, slot, owner, false);
    }

    @Override
    protected Result execute(String player) throws ExecutionException, InterruptedException, IOException {
        Map<String, SnapshotMetadata> unique = new HashMap<>();

        try (OpenedSnapshots opened = this.openSnapshots(false)) {
            List<Snapshot> snapshots = opened.getCopies();

            if (snapshots.isEmpty() == true) {
                Result missing = new Result(ESavedGameStatus.OK, player);

                return missing;
            }

            for (Snapshot snapshot : snapshots) {
                SnapshotMetadata metadata = snapshot.getMetadata();
                String id = metadata.getSnapshotId();
                SnapshotMetadata frozen = metadata.freeze();

                unique.put(id, frozen);
            }
        }

        SnapshotsClient client = this.getSnapshotsClient();

        for (SnapshotMetadata save : unique.values()) {
            Result accountError = this.checkCurrentPlayer(player);

            if (accountError != null) {
                return accountError;
            }

            try {
                this.awaitTask(() -> {
                    Task<String> deleting = client.delete(save);

                    return deleting;
                });
            } catch (ExecutionException error) {
                if (MengineGoogleGameSocialSavedGameOperation.isMissing(error) == false) {
                    throw error;
                }
            }
        }

        // A new save may have appeared while deleting the previous snapshot IDs.
        try (OpenedSnapshots remaining = this.openSnapshots(false)) {
            List<Snapshot> snapshots = remaining.getCopies();

            if (snapshots.isEmpty() == false) {
                Result failure = new Result(ESavedGameStatus.ERROR, "");

                return failure;
            }
        }

        Result deleted = new Result(ESavedGameStatus.OK, player);

        return deleted;
    }
}
