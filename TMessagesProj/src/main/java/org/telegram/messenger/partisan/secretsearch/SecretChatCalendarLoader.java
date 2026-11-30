package org.telegram.messenger.partisan.secretsearch;

import android.text.TextUtils;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.fakepasscode.FakePasscodeUtils;
import org.telegram.messenger.partisan.secretgroups.EncryptedGroup;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.SharedMediaLayout;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public class SecretChatCalendarLoader {

    public static class DayMedia {
        public final int year;
        public final int month;
        public final int dayIndex;
        public final int dayStartSeconds;
        public final int startOffset;
        public final MessageObject messageObject;

        DayMedia(int year, int month, int dayIndex, int dayStartSeconds, int startOffset, MessageObject messageObject) {
            this.year = year;
            this.month = month;
            this.dayIndex = dayIndex;
            this.dayStartSeconds = dayStartSeconds;
            this.startOffset = startOffset;
            this.messageObject = messageObject;
        }
    }

    public static class Result {
        public final int minDate;
        public final List<DayMedia> mediaDays;

        Result(int minDate, List<DayMedia> mediaDays) {
            this.minDate = minDate;
            this.mediaDays = mediaDays;
        }
    }

    private final int account;
    private final long dialogId;
    private final int photosVideosTypeFilter;
    private final boolean isEncryptedGroup;
    private final long selfId;

    private SecretChatCalendarLoader(int account, long dialogId, int photosVideosTypeFilter) {
        this.account = account;
        this.dialogId = dialogId;
        this.photosVideosTypeFilter = photosVideosTypeFilter;
        this.isEncryptedGroup = MessagesController.getInstance(account).isEncryptedGroup(dialogId);
        this.selfId = UserConfig.getInstance(account).getClientUserId();
    }

    public static void load(int account, long dialogId, int photosVideosTypeFilter, Consumer<Result> onLoadedOnUiThread) {
        new SecretChatCalendarLoader(account, dialogId, photosVideosTypeFilter).start(onLoadedOnUiThread);
    }

    private void start(Consumer<Result> onLoadedOnUiThread) {
        List<Long> dialogIds = resolveTargetDialogIds();
        if (dialogIds.isEmpty()) {
            AndroidUtilities.runOnUIThread(() -> onLoadedOnUiThread.accept(new Result(0, Collections.emptyList())));
            return;
        }
        String dialogIdsSql = TextUtils.join(",", dialogIds);
        MessagesStorage.getInstance(account).getStorageQueue().postRunnable(() -> {
            int minDate = queryEarliestMessageDate(dialogIdsSql);
            List<DayMedia> mediaDays = minDate > 0 ? queryMediaDays(dialogIdsSql) : Collections.emptyList();
            Result result = new Result(minDate, mediaDays);
            AndroidUtilities.runOnUIThread(() -> onLoadedOnUiThread.accept(result));
        });
    }

    private List<Long> resolveTargetDialogIds() {
        if (!isEncryptedGroup) {
            return Collections.singletonList(dialogId);
        }
        EncryptedGroup encryptedGroup = MessagesController.getInstance(account).getEncryptedGroupByDialogId(dialogId);
        return encryptedGroup != null ? encryptedGroup.getInnerEncryptedChatDialogIds() : Collections.emptyList();
    }

    private int queryEarliestMessageDate(String dialogIdsSql) {
        SQLiteCursor cursor = null;
        try {
            cursor = MessagesStorage.getInstance(account).getDatabase().queryFinalized(
                    "SELECT MIN(date) FROM messages_v2 WHERE uid IN (" + dialogIdsSql + ") AND date > 0");
            if (cursor.next() && !cursor.isNull(0)) {
                return cursor.intValue(0);
            }
        } catch (Exception e) {
            FileLog.e(e);
        } finally {
            if (cursor != null) {
                cursor.dispose();
            }
        }
        return 0;
    }

    private List<DayMedia> queryMediaDays(String dialogIdsSql) {
        List<DayMedia> mediaDays = new ArrayList<>();
        Set<Integer> seenDayKeys = new HashSet<>();
        Calendar calendar = Calendar.getInstance();
        SQLiteCursor cursor = null;
        try {
            cursor = MessagesStorage.getInstance(account).getDatabase().queryFinalized(
                    "SELECT m.date, m.mid, m.uid, m.data FROM media_v4 AS m"
                            + " WHERE m.uid IN (" + dialogIdsSql + ") AND m.type = " + MediaDataController.MEDIA_PHOTOVIDEO
                            + " ORDER BY m.date DESC, m.mid DESC");
            int mediaOffset = 0;
            while (cursor.next()) {
                int msgDate = cursor.intValue(0);
                if (msgDate <= 0) {
                    continue;
                }
                int mid = cursor.intValue(1);
                long uid = cursor.longValue(2);
                if (isHidden(uid, mid)) {
                    continue;
                }
                mediaOffset++;
                calendar.setTimeInMillis(msgDate * 1000L);
                int year = calendar.get(Calendar.YEAR);
                int month = calendar.get(Calendar.MONTH);
                int dayIndex = calendar.get(Calendar.DAY_OF_MONTH) - 1;
                int dayKey = year * 10000 + month * 100 + dayIndex;
                if (seenDayKeys.contains(dayKey)) {
                    continue;
                }
                MessageObject messageObject = readMediaMessageOrNull(cursor, mid, uid, msgDate);
                if (messageObject == null) {
                    continue;
                }
                seenDayKeys.add(dayKey);
                int dayStartSeconds = startOfDaySeconds(calendar);
                mediaDays.add(new DayMedia(year, month, dayIndex, dayStartSeconds, mediaOffset, messageObject));
            }
        } catch (Exception e) {
            FileLog.e(e);
        } finally {
            if (cursor != null) {
                cursor.dispose();
            }
        }
        return mediaDays;
    }

    private MessageObject readMediaMessageOrNull(SQLiteCursor cursor, int mid, long uid, int msgDate) {
        NativeByteBuffer data = null;
        TLRPC.Message message = null;
        try {
            data = cursor.byteBufferValue(3);
            if (data != null) {
                message = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
                if (message != null) {
                    message.readAttachPath(data, selfId);
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        } finally {
            if (data != null) {
                data.reuse();
            }
        }
        if (message == null) {
            return null;
        }
        message.id = mid;
        message.dialog_id = uid;
        if (message.date == 0) {
            message.date = msgDate;
        }
        MessageObject messageObject = new MessageObject(account, message, false, false);
        return matchesMediaFilter(messageObject) ? messageObject : null;
    }

    private boolean matchesMediaFilter(MessageObject messageObject) {
        if (messageObject.isSecretMedia()) {
            return false;
        }
        boolean isVideo = messageObject.isVideo();
        boolean isPhoto = messageObject.messageOwner.media instanceof TLRPC.TL_messageMediaPhoto
                && messageObject.messageOwner.media.photo != null
                && !messageObject.photoThumbs.isEmpty();
        if (photosVideosTypeFilter == SharedMediaLayout.FILTER_PHOTOS_ONLY) {
            return isPhoto;
        }
        if (photosVideosTypeFilter == SharedMediaLayout.FILTER_VIDEOS_ONLY) {
            return isVideo;
        }
        return isPhoto || isVideo;
    }

    private boolean isHidden(long uid, int mid) {
        return FakePasscodeUtils.isHideMessage(account, uid, mid)
                || isEncryptedGroup && FakePasscodeUtils.isHideMessage(account, dialogId, mid);
    }

    private static int startOfDaySeconds(Calendar calendar) {
        Calendar dayStart = (Calendar) calendar.clone();
        dayStart.set(Calendar.HOUR_OF_DAY, 0);
        dayStart.set(Calendar.MINUTE, 0);
        dayStart.set(Calendar.SECOND, 0);
        dayStart.set(Calendar.MILLISECOND, 0);
        return (int) (dayStart.getTimeInMillis() / 1000L);
    }
}
