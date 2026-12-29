package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;

import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * An update that SmartTube's updater has found and downloaded.
 */
class FlexUpdate {
    private static final String FROM_SMARTTUBE = "Update to SmartTube ";
    private static FlexUpdate sFound;
    final String version;
    /** What's new in Flex */
    final List<String> own = new ArrayList<>();
    /** The version of SmartTube that comes with it, or null if that one's the same as before */
    String base;
    /** What's new in that */
    final List<String> theirs = new ArrayList<>();
    final Runnable install;

    FlexUpdate(String version, List<String> changes, Runnable install) {
        this.version = version;
        this.install = install;
        for (String change : changes) {
            if (change.startsWith(FROM_SMARTTUBE)) {
                base = change.substring(FROM_SMARTTUBE.length()).trim();
            } else if (base == null) {
                own.add(change);
            } else {
                theirs.addAll(tidy(change));
            }
        }
    }

    /**
     * SmartTube has a page of plain text for it: the app and the version, "Changelog:", and a line for each change.
     */
    static FlexUpdate from(Context context, ErrorFragmentData data) {
        String[] lines = data.getMessage() != null ? data.getMessage().split("\n") : new String[]{""};
        String title = lines[0].replace(context.getString(R.string.update_changelog) + ":", "");
        List<String> changes = new ArrayList<>();
        for (String line : Arrays.asList(lines).subList(1, lines.length)) {
            if (line.startsWith("- ")) {
                changes.add(line.substring(2).trim());
            }
        }
        return new FlexUpdate(version(context, title), changes, data::onAction);
    }

    /** Without the app's name in front */
    static String version(Context context, CharSequence title) {
        return title.toString().replace(context.getString(R.string.app_name), "").trim();
    }

    /**
     * SmartTube's changes are notes between programmers, such as "fix(player): show the clock; chore: update SharedModules".
     */
    static List<String> tidy(String change) {
        List<String> result = new ArrayList<>();
        for (String part : change.split(";")) {
            part = part.trim();
            if (part.isEmpty() || part.matches("(?i)(bump|chore|lint|refactor|build|ci|test|tests|docs|style|merge|update (mediaservice|shared)).*")) {
                continue;
            }
            // "fix(player): text" and "feat: text"
            String text = part.replaceFirst("(?i)^(fix|feat|perf|feature)(\\(([^)]*)\\))?:\\s*", "$3: ").replaceFirst("^: ", "").trim();
            if (!text.isEmpty()) {
                result.add(text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1));
            }
        }
        return result;
    }

    List<String> getOwn(Context context) {
        return own.isEmpty() && theirs.isEmpty() ? Collections.singletonList(context.getString(R.string.flex_update_small)) : own;
    }

    /** One line for the notice on home */
    String getSummary(Context context) {
        return !own.isEmpty() ? own.get(0) : base != null ? context.getString(R.string.flex_update_theirs, base)
                : context.getString(R.string.flex_update_small);
    }

    // region The one that was found

    static void setFound(FlexUpdate update) {
        sFound = update;
    }

    /** @return null if there's none, or if it was put off */
    static FlexUpdate getFound(Context context) {
        return sFound != null && !sFound.version.equals(new FlexPrefs(context).getLater()) ? sFound : null;
    }

    // endregion
}
