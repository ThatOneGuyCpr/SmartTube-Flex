package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import com.liskovsoft.googlecommon.common.helpers.RetrofitOkHttpHelper;
import com.liskovsoft.mediaserviceinterfaces.data.ItemGroup;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.youtubeapi.app.AppService;
import com.liskovsoft.youtubeapi.common.helpers.AppClient;
import com.liskovsoft.youtubeapi.common.helpers.PostDataHelper;
import com.liskovsoft.youtubeapi.playlist.PlaylistApiHelper;
import com.liskovsoft.youtubeapi.playlistgroups.PlaylistGroupServiceImpl;
import com.liskovsoft.youtubeapi.service.YouTubeSignInService;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Changes the order of a playlist, on YouTube or in the ones SmartTube keeps on the TV.<br/>
 * SmartTube can add to a playlist and remove from it, but not move things around.
 */
class FlexPlaylistOrder {
    static final int SAVED = 0;
    /** YouTube took it, and still has the old order. Playlists that are sorted by date do that. */
    static final int KEPT = 1;
    static final int FAILED = 2;
    private static final String TAG = FlexPlaylistOrder.class.getSimpleName();
    private static final String WATCH_LATER = "WL";
    /** SmartTube makes these up for its own playlists. YouTube's are longer. */
    private static final int LOCAL_ID_LENGTH = 12;
    private static final int TIMEOUT_MS = 15_000;
    private static final int CHECKS = 3;
    private static final int CHECK_DELAY_MS = 1_000;
    /** One at a time, as a move depends on the ones before it */
    private static final ExecutorService sWorker = Executors.newSingleThreadExecutor();
    private static final Handler sHandler = new Handler(Looper.getMainLooper());

    interface Callback<T> {
        void onResult(T result);
    }

    /** Tests put their own here */
    interface YouTube {
        String post(String call, String data) throws IOException;
    }

    static YouTube sTestYouTube;

    /** A place in a playlist. Every one has an id of its own, apart from the video's. */
    static class Place {
        final String id;
        final int index;

        Place(String id, int index) {
            this.id = id;
            this.index = index;
        }
    }

    /**
     * @param videoId one that's in there
     * @param callback gets true for the person's own playlists
     */
    static void canChange(String playlistId, String videoId, Callback<Boolean> callback) {
        sWorker.execute(() -> {
            boolean result = false;
            try {
                if (!isOnYouTube(playlistId)) {
                    result = PlaylistGroupServiceImpl.findPlaylistGroup(playlistId) != null;
                } else if (signIn()) { // these are the ones it could be saved to
                    result = post("playlist/get_add_to_playlist", PlaylistApiHelper.getPlaylistsInfoQuery(videoId))
                            .contains("\"playlistId\":\"" + playlistId + "\"");
                }
            } catch (IOException | RuntimeException e) {
                Log.e(TAG, "Can't tell whose playlist it is: %s", e.getMessage());
            }
            boolean canChange = result;
            sHandler.post(() -> callback.onResult(canChange));
        });
    }

    /**
     * @param neighborId the video that it goes next to
     * @param after whether it goes after that one, or before
     */
    static void move(String playlistId, String videoId, String neighborId, boolean after, Callback<Integer> callback) {
        sWorker.execute(() -> {
            int result = FAILED;
            try {
                if (isOnYouTube(playlistId)) {
                    result = signIn() ? moveOnYouTube(playlistId, videoId, neighborId, after) : FAILED;
                    if (result == SAVED) {
                        moveLocally(playlistId, videoId, neighborId, after); // SmartTube may have a copy
                    }
                } else {
                    result = moveLocally(playlistId, videoId, neighborId, after) ? SAVED : FAILED;
                }
            } catch (IOException | JSONException | RuntimeException e) {
                Log.e(TAG, "Can't move a video: %s", e.getMessage());
            }
            int done = result;
            sHandler.post(() -> callback.onResult(done));
        });
    }

    private static int moveOnYouTube(String playlistId, String videoId, String neighborId, boolean after) throws IOException, JSONException {
        Place place = find(playlistId, videoId);
        Place neighbor = find(playlistId, neighborId);
        if (place == null || neighbor == null) {
            return FAILED;
        }

        String answer = post("browse/edit_playlist", PostDataHelper.createQueryTV(getMoveQuery(playlistId, place.id, neighbor.id, after)));
        String status = new JSONObject(answer).optString("status");
        if (!status.isEmpty() && !status.equals("STATUS_SUCCEEDED")) {
            Log.e(TAG, "YouTube didn't move a video: %s", status);
            return FAILED;
        }

        for (int i = 0; i < CHECKS; i++) { // it can take a moment
            Place now = find(playlistId, videoId);
            Place nextTo = find(playlistId, neighborId);
            if (now != null && nextTo != null && now.index == nextTo.index + (after ? 1 : -1)) {
                return SAVED;
            }
            SystemClock.sleep(CHECK_DELAY_MS);
        }
        return KEPT;
    }

    static String getMoveQuery(String playlistId, String placeId, String neighborId, boolean after) {
        return String.format("\"playlistId\":\"%s\",\"actions\":[{\"action\":\"%s\",\"setVideoId\":\"%s\",\"%s\":\"%s\"}]",
                playlistId, after ? "ACTION_MOVE_VIDEO_AFTER" : "ACTION_MOVE_VIDEO_BEFORE", placeId,
                after ? "movedSetVideoIdPredecessor" : "movedSetVideoIdSuccessor", neighborId);
    }

    /**
     * YouTube only tells an app for TVs the id of the place that's about to play, so this asks for it like that.
     */
    static Place find(String playlistId, String videoId) throws IOException, JSONException {
        String answer = post("next", PostDataHelper.createQueryTV(
                String.format("\"videoId\":\"%s\",\"playlistId\":\"%s\"", videoId, playlistId)));
        JSONObject current = new JSONObject(answer).optJSONObject("currentVideoEndpoint");
        JSONObject watch = current != null ? current.optJSONObject("watchEndpoint") : null;
        if (watch == null || !videoId.equals(watch.optString("videoId")) || !watch.has("playlistSetVideoId")) {
            return null;
        }
        return new Place(watch.getString("playlistSetVideoId"), watch.optInt("index"));
    }

    private static boolean moveLocally(String playlistId, String videoId, String neighborId, boolean after) {
        ItemGroup group = PlaylistGroupServiceImpl.findPlaylistGroup(playlistId);
        ItemGroup.Item item = group != null ? group.findItem(videoId) : null;
        if (item == null || group.findItem(neighborId) == null) {
            return false;
        }
        group.add(item); // puts it first, and has everything saved in a few seconds
        List<ItemGroup.Item> items = group.getItems();
        items.remove(item);
        items.add(items.indexOf(group.findItem(neighborId)) + (after ? 1 : 0), item);
        return true;
    }

    private static boolean isOnYouTube(String playlistId) {
        return playlistId.equals(WATCH_LATER) || playlistId.length() > LOCAL_ID_LENGTH;
    }

    private static boolean signIn() {
        if (sTestYouTube != null) {
            return true;
        }
        if (!YouTubeSignInService.instance().isSigned()) {
            return false;
        }
        YouTubeSignInService.instance().checkAuth();
        return true;
    }

    private static String post(String call, String data) throws IOException {
        if (sTestYouTube != null) {
            return sTestYouTube.post(call, data);
        }
        HttpURLConnection connection = (HttpURLConnection) new URL("https://www.youtube.com/youtubei/v1/" + call + "?prettyPrint=false").openConnection();
        try {
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("User-Agent", AppClient.TV.userAgent);
            connection.setRequestProperty("Referer", "https://www.youtube.com/tv");
            String visitor = AppService.instance().getVisitorData();
            if (visitor != null) {
                connection.setRequestProperty("X-Goog-Visitor-Id", visitor);
            }
            for (Map.Entry<String, String> header : RetrofitOkHttpHelper.getAuthHeaders().entrySet()) {
                if (header.getValue() != null) {
                    connection.setRequestProperty(header.getKey(), header.getValue());
                }
            }
            try (OutputStream out = connection.getOutputStream()) {
                out.write(data.getBytes("UTF-8"));
            }
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("YouTube answered " + connection.getResponseCode() + " to " + call);
            }
            ByteArrayOutputStream result = new ByteArrayOutputStream();
            try (InputStream in = connection.getInputStream()) {
                byte[] buffer = new byte[16 * 1024];
                for (int count = in.read(buffer); count != -1; count = in.read(buffer)) {
                    result.write(buffer, 0, count);
                }
            }
            return result.toString("UTF-8");
        } finally {
            connection.disconnect();
        }
    }
}
