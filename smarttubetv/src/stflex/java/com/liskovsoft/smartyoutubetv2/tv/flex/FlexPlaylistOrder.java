package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;

import com.liskovsoft.googlecommon.common.helpers.RetrofitOkHttpHelper;
import com.liskovsoft.mediaserviceinterfaces.data.ItemGroup;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SimpleMediaItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.youtubeapi.app.AppService;
import com.liskovsoft.youtubeapi.channelgroups.models.ItemImpl;
import com.liskovsoft.youtubeapi.common.helpers.AppClient;
import com.liskovsoft.youtubeapi.common.helpers.PostDataHelper;
import com.liskovsoft.youtubeapi.playlist.PlaylistApiHelper;
import com.liskovsoft.youtubeapi.playlistgroups.PlaylistGroupServiceImpl;
import com.liskovsoft.youtubeapi.service.YouTubeSignInService;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Changes a playlist, on YouTube or one of those SmartTube keeps on the TV.<br/>
 * SmartTube can add a video to a playlist and remove it, but not move things around, and only one at a time.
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

    /** In one go. More may be too much for YouTube. */
    private static final int ACTIONS_MAX = 50;

    interface Callback<T> {
        void onResult(T result);
    }

    interface Progress {
        void onProgress(int done, int all);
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

        if (!edit(playlistId, Collections.singletonList(getMoveAction(place.id, neighbor.id, after)))) {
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

    // region Several at once

    /**
     * Puts them next to each other, in this order.
     * @param neighborId the video that they go next to
     * @param after whether they go after that one, or before
     */
    static void moveAll(String playlistId, List<String> videoIds, String neighborId, boolean after, Progress progress, Callback<Integer> callback) {
        run("move videos", callback, () -> {
            if (!isOnYouTube(playlistId)) {
                return moveAllLocally(playlistId, videoIds, neighborId, after) ? SAVED : FAILED;
            }
            if (!signIn()) {
                return FAILED;
            }
            int all = videoIds.size();
            Place neighbor = find(playlistId, neighborId);
            String previous = null;
            List<String> actions = new ArrayList<>();
            for (int i = 0; i < all; i++) {
                tell(progress, i, all);
                Place place = find(playlistId, videoIds.get(i));
                if (place == null || neighbor == null) {
                    return FAILED;
                }
                actions.add(previous == null ? getMoveAction(place.id, neighbor.id, after) : getMoveAction(place.id, previous, true));
                previous = place.id;
            }
            tell(progress, all, all);
            if (!edit(playlistId, actions)) {
                return FAILED;
            }
            for (int i = 0; i < CHECKS; i++) { // it can take a moment
                Place edge = find(playlistId, videoIds.get(after ? 0 : all - 1));
                Place nextTo = find(playlistId, neighborId);
                if (edge != null && nextTo != null && edge.index == nextTo.index + (after ? 1 : -1)) {
                    moveAllLocally(playlistId, videoIds, neighborId, after); // SmartTube may have a copy
                    return SAVED;
                }
                SystemClock.sleep(CHECK_DELAY_MS);
            }
            return KEPT;
        });
    }

    private static boolean moveAllLocally(String playlistId, List<String> videoIds, String neighborId, boolean after) {
        String previous = null;
        for (String videoId : videoIds) {
            if (!(previous == null ? moveLocally(playlistId, videoId, neighborId, after) : moveLocally(playlistId, videoId, previous, true))) {
                return false;
            }
            previous = videoId;
        }
        return true;
    }

    /**
     * @param videoIds these are gone afterwards
     * @param copies of these, that many copies are gone. At least one more has to be in there.
     */
    static void remove(String playlistId, List<String> videoIds, Map<String, Integer> copies, Progress progress, Callback<Integer> callback) {
        run("remove videos", callback, () -> {
            if (isOnYouTube(playlistId)) {
                if (!signIn()) {
                    return FAILED;
                }
                List<String> actions = new ArrayList<>();
                for (String videoId : videoIds) {
                    actions.add("{\"action\":\"ACTION_REMOVE_VIDEO_BY_VIDEO_ID\",\"removedVideoId\":\"" + videoId + "\"}");
                }
                if (!edit(playlistId, actions)) {
                    return FAILED;
                }
                int done = 0;
                for (Map.Entry<String, Integer> entry : copies.entrySet()) {
                    tell(progress, done++, copies.size());
                    if (!removeCopies(playlistId, entry.getKey(), entry.getValue())) {
                        return FAILED;
                    }
                }
            }
            ItemGroup group = PlaylistGroupServiceImpl.findPlaylistGroup(playlistId); // these have no doubles
            if (group != null) {
                for (String videoId : videoIds) {
                    group.remove(videoId);
                }
            }
            return group != null || isOnYouTube(playlistId) ? SAVED : FAILED;
        });
    }

    /** By place, as a video's own id would take all of them */
    private static boolean removeCopies(String playlistId, String videoId, int count) throws IOException, JSONException {
        Set<String> removed = new HashSet<>();
        for (int i = 0; i < count; i++) {
            Place place = find(playlistId, videoId);
            for (int j = 0; j < CHECKS && place != null && removed.contains(place.id); j++) { // it can take a moment
                SystemClock.sleep(CHECK_DELAY_MS);
                place = find(playlistId, videoId);
            }
            if (place == null || !removed.add(place.id)
                    || !edit(playlistId, Collections.singletonList("{\"action\":\"ACTION_REMOVE_VIDEO\",\"setVideoId\":\"" + place.id + "\"}"))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Adds what isn't in there yet.
     */
    static void add(String playlistId, List<Video> videos, Progress progress, Callback<Integer> callback) {
        run("add videos", callback, () -> {
            if (isOnYouTube(playlistId)) {
                if (!signIn()) {
                    return FAILED;
                }
                List<String> actions = new ArrayList<>();
                int done = 0;
                for (Video video : videos) {
                    tell(progress, done++, videos.size());
                    JSONObject playlist = findPlaylist(getPlaylists(video.videoId), playlistId);
                    if (playlist == null) {
                        return FAILED;
                    }
                    if (!"ALL".equals(playlist.optString("containsSelectedVideos"))) {
                        actions.add("{\"action\":\"ACTION_ADD_VIDEO\",\"addedVideoId\":\"" + video.videoId + "\"}");
                    }
                }
                if (!edit(playlistId, actions)) {
                    return FAILED;
                }
            }
            ItemGroup group = PlaylistGroupServiceImpl.findPlaylistGroup(playlistId);
            if (group != null) {
                for (int i = videos.size() - 1; i >= 0; i--) { // each goes on top
                    if (!group.contains(videos.get(i).videoId)) {
                        group.add(ItemImpl.fromMediaItem(SimpleMediaItem.from(videos.get(i))));
                    }
                }
            }
            return group != null || isOnYouTube(playlistId) ? SAVED : FAILED;
        });
    }

    /**
     * The person's own playlists, id to name.
     * @param videoId YouTube wants to know what it's for
     */
    static void getOwn(String videoId, Callback<Map<String, String>> callback) {
        sWorker.execute(() -> {
            Map<String, String> result = new LinkedHashMap<>();
            try {
                if (signIn()) {
                    for (JSONObject playlist : getPlaylists(videoId)) {
                        JSONObject title = playlist.optJSONObject("title");
                        if (title != null && !title.optString("simpleText").isEmpty()) {
                            result.put(playlist.optString("playlistId"), title.optString("simpleText"));
                        }
                    }
                }
            } catch (IOException | JSONException | RuntimeException e) {
                Log.e(TAG, "Can't get the playlists: %s", e.getMessage());
            }
            for (ItemGroup group : new ArrayList<>(PlaylistGroupServiceImpl.getPlaylistGroups())) {
                if (!result.containsKey(group.getId()) && !result.containsValue(group.getTitle())) { // it may be a copy
                    result.put(group.getId(), group.getTitle());
                }
            }
            sHandler.post(() -> callback.onResult(result));
        });
    }

    private static List<JSONObject> getPlaylists(String videoId) throws IOException, JSONException {
        List<JSONObject> result = new ArrayList<>();
        JSONArray contents = new JSONObject(post("playlist/get_add_to_playlist", PlaylistApiHelper.getPlaylistsInfoQuery(videoId))).optJSONArray("contents");
        JSONObject content = contents != null ? contents.optJSONObject(0) : null;
        JSONObject renderer = content != null ? content.optJSONObject("addToPlaylistRenderer") : null;
        JSONArray playlists = renderer != null ? renderer.optJSONArray("playlists") : null;
        for (int i = 0; playlists != null && i < playlists.length(); i++) {
            JSONObject playlist = playlists.getJSONObject(i).optJSONObject("playlistAddToOptionRenderer");
            if (playlist != null) {
                result.add(playlist);
            }
        }
        return result;
    }

    private static JSONObject findPlaylist(List<JSONObject> playlists, String playlistId) {
        for (JSONObject playlist : playlists) {
            if (playlistId.equals(playlist.optString("playlistId"))) {
                return playlist;
            }
        }
        return null;
    }

    private static String getMoveAction(String placeId, String neighborId, boolean after) {
        return String.format("{\"action\":\"%s\",\"setVideoId\":\"%s\",\"%s\":\"%s\"}",
                after ? "ACTION_MOVE_VIDEO_AFTER" : "ACTION_MOVE_VIDEO_BEFORE", placeId,
                after ? "movedSetVideoIdPredecessor" : "movedSetVideoIdSuccessor", neighborId);
    }

    /** @return whether YouTube did all of it */
    private static boolean edit(String playlistId, List<String> actions) throws IOException, JSONException {
        for (int i = 0; i < actions.size(); i += ACTIONS_MAX) {
            String some = TextUtils.join(",", actions.subList(i, Math.min(actions.size(), i + ACTIONS_MAX)));
            String answer = post("browse/edit_playlist", PostDataHelper.createQueryTV(
                    "\"playlistId\":\"" + playlistId + "\",\"actions\":[" + some + "]"));
            String status = new JSONObject(answer).optString("status");
            if (!status.isEmpty() && !status.equals("STATUS_SUCCEEDED")) {
                Log.e(TAG, "YouTube didn't change the playlist: %s", status);
                return false;
            }
        }
        return true;
    }

    private interface Change {
        int run() throws IOException, JSONException;
    }

    private static void run(String what, Callback<Integer> callback, Change change) {
        sWorker.execute(() -> {
            int result = FAILED;
            try {
                result = change.run();
            } catch (IOException | JSONException | RuntimeException e) {
                Log.e(TAG, "Can't %s: %s", what, e.getMessage());
            }
            int done = result;
            sHandler.post(() -> callback.onResult(done));
        });
    }

    private static void tell(Progress progress, int done, int all) {
        sHandler.post(() -> progress.onProgress(done, all));
    }

    // endregion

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
