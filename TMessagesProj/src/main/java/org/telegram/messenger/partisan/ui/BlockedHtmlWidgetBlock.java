package org.telegram.messenger.partisan.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.text.SpannableStringBuilder;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.RichMessageLayout;
import org.telegram.messenger.partisan.HtmlMessageBlocker;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.UnsupportedBlockDrawable;

public class BlockedHtmlWidgetBlock extends RichMessageLayout.RichBlock {
    private final UnsupportedBlockDrawable unsupportedBlockDrawable;
    private final int blockWidth;
    private final int blockHeight;

    public BlockedHtmlWidgetBlock(RichMessageLayout root, Rect padding, int maxWidth) {
        super(root, padding, maxWidth);
        Theme.ResourcesProvider resourcesProvider = getResourcesProvider();
        unsupportedBlockDrawable = new UnsupportedBlockDrawable(resourcesProvider);
        unsupportedBlockDrawable.setTitle(LocaleController.getString(R.string.HtmlMessageBlockedTitle));
        unsupportedBlockDrawable.setSubtitle(HtmlMessageBlocker.shouldShowBlockedSubtitle()
                ? LocaleController.getString(R.string.HtmlMessageBlockedText)
                : "");
        unsupportedBlockDrawable.setButtonText("");
        blockWidth = this.maxWidth;
        blockHeight = unsupportedBlockDrawable.measure(blockWidth);
    }

    @Override
    public int getHeight() {
        return padding.top + blockHeight + padding.bottom;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Theme.ResourcesProvider resourcesProvider = getResourcesProvider();
        Paint bgPaint = resourcesProvider != null
                ? resourcesProvider.getPaint(Theme.key_paint_chatActionBackground)
                : null;
        if (bgPaint == null) {
            bgPaint = Theme.getThemePaint(Theme.key_paint_chatActionBackground);
        }
        if (bgPaint != null) {
            canvas.drawRoundRect(0, 0, blockWidth, blockHeight, dp(18), dp(18), bgPaint);
        }
        boolean gradientService = resourcesProvider != null ? resourcesProvider.hasGradientService() : Theme.hasGradientService();
        if (gradientService && Theme.chat_actionBackgroundGradientDarkenPaint != null) {
            canvas.drawRoundRect(0, 0, blockWidth, blockHeight, dp(18), dp(18), Theme.chat_actionBackgroundGradientDarkenPaint);
        }
        unsupportedBlockDrawable.updateColors();
        unsupportedBlockDrawable.setBounds(0, 0, blockWidth, blockHeight);
        unsupportedBlockDrawable.draw(canvas);
    }

    @Override
    public void appendAccessibilityText(SpannableStringBuilder sb) {
        sb.append(LocaleController.getString(R.string.HtmlMessageBlockedTitle));
    }

    private Theme.ResourcesProvider getResourcesProvider() {
        return root.getCell() != null ? root.getCell().getResourcesProvider() : null;
    }
}
