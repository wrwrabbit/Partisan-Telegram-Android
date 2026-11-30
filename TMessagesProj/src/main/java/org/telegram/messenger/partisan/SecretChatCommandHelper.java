package org.telegram.messenger.partisan;

import android.text.Spannable;
import android.text.Spanned;
import android.text.style.ClickableSpan;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.ui.Components.TextStyleSpan;
import org.telegram.ui.Components.URLSpanBotCommand;
import org.telegram.ui.Components.URLSpanMono;
import org.telegram.utils.code.highlight.CodeHighlighting;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SecretChatCommandHelper {
    private static final int MAX_COMMANDS_PER_MESSAGE = 100;
    private static final Pattern COMMAND_PATTERN = Pattern.compile("(^|\\s)(/[a-zA-Z\\d_]{1,255})");

    public static void addCommandSpansIfSecretChat(MessageObject messageObject, CharSequence text) {
        if (messageObject == null || !(text instanceof Spannable)) {
            return;
        }
        if (!DialogObject.isEncryptedDialog(messageObject.getDialogId())) {
            return;
        }
        Spannable spannable = (Spannable) text;
        int spanType = messageObject.isOutOwner() ? 1 : 0;
        Matcher matcher = COMMAND_PATTERN.matcher(spannable);
        int count = 0;
        while (matcher.find() && count < MAX_COMMANDS_PER_MESSAGE) {
            int start = matcher.start(2);
            int end = matcher.end(2);
            if (hasOverlappingExcludedSpan(spannable, start, end)) {
                continue;
            }
            String command = spannable.subSequence(start, end).toString();
            spannable.setSpan(new URLSpanBotCommand(command, spanType), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            count++;
        }
    }

    private static boolean hasOverlappingExcludedSpan(Spannable spannable, int start, int end) {
        if (hasOverlappingSpan(spannable, start, end, ClickableSpan.class)
                || hasOverlappingSpan(spannable, start, end, URLSpanMono.class)
                || hasOverlappingSpan(spannable, start, end, CodeHighlighting.Span.class)) {
            return true;
        }
        TextStyleSpan[] styleSpans = spannable.getSpans(start, end, TextStyleSpan.class);
        for (TextStyleSpan span : styleSpans) {
            if (spannable.getSpanEnd(span) > start && spannable.getSpanStart(span) < end) {
                int flags = span.getStyleFlags();
                if ((flags & (TextStyleSpan.FLAG_STYLE_MONO | TextStyleSpan.FLAG_STYLE_CODE)) != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private static <T> boolean hasOverlappingSpan(Spannable spannable, int start, int end, Class<T> spanClass) {
        T[] spans = spannable.getSpans(start, end, spanClass);
        for (T span : spans) {
            if (spannable.getSpanEnd(span) > start && spannable.getSpanStart(span) < end) {
                return true;
            }
        }
        return false;
    }
}
