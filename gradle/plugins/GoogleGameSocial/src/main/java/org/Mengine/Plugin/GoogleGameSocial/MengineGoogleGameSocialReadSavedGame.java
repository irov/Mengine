package org.Mengine.Plugin.GoogleGameSocial;

import com.google.android.gms.games.snapshot.Snapshot;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import java.util.concurrent.ExecutionException;

final class MengineGoogleGameSocialReadSavedGame extends MengineGoogleGameSocialSavedGameOperation {
    MengineGoogleGameSocialReadSavedGame(MengineGoogleGameSocialPlugin _plugin, int _requestId, String _slot, String _owner) {
        super("readSavedGame", _plugin, _requestId, _slot, _owner, true);
    }

    @Override
    protected Result execute(String _player) throws ExecutionException, InterruptedException, IOException, NoSuchAlgorithmException {
        SortedMap<String, byte[]> contents;

        try (OpenedSnapshots opened = this.openSnapshots(false)) {
            List<Snapshot> snapshots = opened.getCopies();
            contents = MengineGoogleGameSocialSavedGameOperation.readContents(snapshots);
        }

        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder();
        List<String> saves = new ArrayList<>();

        for (byte[] data : contents.values()) {
            ByteBuffer bytes = ByteBuffer.wrap(data);
            CharBuffer text = decoder.decode(bytes);
            String save = text.toString();

            saves.add(save);
        }

        String fingerprint = MengineGoogleGameSocialSavedGameOperation.getFingerprint(contents);

        Result result = new Result(ESavedGameStatus.OK, _player, fingerprint, saves);

        return result;
    }
}
