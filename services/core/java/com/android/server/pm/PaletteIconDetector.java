/*
 * Copyright (C) 2026 RisingOS Revived
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.server.pm;

import android.annotation.NonNull;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.util.ArraySet;
import android.util.Slog;
import android.util.TypedValue;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.util.ArrayDeque;

/**
 * Finds out whether a launcher icon is drawn with the colors of the system palette, by following
 * the resources that the icon refers to. Nothing is drawn.
 */
final class PaletteIconDetector {

    private static final String TAG = "PaletteIconDetector";

    private static final String PALETTE_PACKAGE = "android";
    private static final String PALETTE_TYPE = "color";
    private static final String PALETTE_PREFIX = "system_";

    /** No real icon comes near this, it only bounds the work for a broken one. */
    private static final int MAX_RESOURCES = 512;

    private PaletteIconDetector() {}

    static boolean usesPalette(@NonNull PackageManager pm, @NonNull ActivityInfo activity) {
        try {
            final Resources res = pm.getResourcesForApplication(activity.applicationInfo);
            return usesPalette(res, activity.getIconResource(),
                    activity.applicationInfo.roundIconRes);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            Slog.w(TAG, "Cannot read the icon of " + activity.packageName, e);
            return false;
        }
    }

    private static boolean usesPalette(Resources res, int... icons) {
        final ArraySet<Integer> seen = new ArraySet<>();
        final ArrayDeque<Integer> pending = new ArrayDeque<>();
        for (int icon : icons) {
            enqueue(icon, seen, pending);
        }
        final TypedValue value = new TypedValue();
        while (!pending.isEmpty()) {
            final int id = pending.remove();
            try {
                if (isPaletteColor(res, id)) {
                    return true;
                }
                res.getValue(id, value, /* resolveRefs= */ false);
                if (value.type == TypedValue.TYPE_REFERENCE) {
                    enqueue(value.data, seen, pending);
                } else if (value.type == TypedValue.TYPE_STRING && value.string != null
                        && value.string.toString().endsWith(".xml")) {
                    enqueueReferences(res, id, seen, pending);
                }
            } catch (Resources.NotFoundException | XmlPullParserException | IOException e) {
                // This part of the icon cannot be read, the others may still use the palette.
            }
        }
        return false;
    }

    private static boolean isPaletteColor(Resources res, int id) {
        return PALETTE_PACKAGE.equals(res.getResourcePackageName(id))
                && PALETTE_TYPE.equals(res.getResourceTypeName(id))
                && res.getResourceEntryName(id).startsWith(PALETTE_PREFIX);
    }

    private static void enqueueReferences(Resources res, int xml, ArraySet<Integer> seen,
            ArrayDeque<Integer> pending) throws XmlPullParserException, IOException {
        try (XmlResourceParser parser = res.getXml(xml)) {
            int event;
            while ((event = parser.next()) != XmlPullParser.END_DOCUMENT) {
                if (event != XmlPullParser.START_TAG) {
                    continue;
                }
                for (int i = 0; i < parser.getAttributeCount(); i++) {
                    enqueue(parser.getAttributeResourceValue(i, Resources.ID_NULL), seen, pending);
                }
            }
        }
    }

    private static void enqueue(int id, ArraySet<Integer> seen, ArrayDeque<Integer> pending) {
        if (id != Resources.ID_NULL && seen.size() < MAX_RESOURCES && seen.add(id)) {
            pending.add(id);
        }
    }
}
