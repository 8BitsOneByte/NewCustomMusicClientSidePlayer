package org.exmple.newcustommusicclientsideplayer.client.gui.utils;

import com.ibm.icu.text.BreakIterator;
import com.ibm.icu.util.ULocale;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;

public final class CTextWrapper {
    private static final int TOOLTIP_WIDTH = 170;

    private CTextWrapper() {
    }

    public static Tooltip tooltip(Font font, Component message) {
        return Tooltip.create(multiline(wrap(font, message, TOOLTIP_WIDTH)), message);
    }

    public static Component multiline(List<Component> lines) {
        MutableComponent result = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) result.append("\n");
            result.append(lines.get(i));
        }
        return result;
    }

    public static List<Component> wrap(Font font, Component message, int width) {
        Text text = new Text();
        StringDecomposer.iterateFormatted(message, Style.EMPTY, (index, style, codePoint) -> {
            text.append(codePoint, style);
            return true;
        });
        return text.lines(font, width, false);
    }

    public static List<Component> wrapPath(Font font, String path, int width) {
        Text text = new Text();
        path.codePoints().forEach(codePoint -> text.append(codePoint, Style.EMPTY));
        return text.lines(font, width, true);
    }

    private static final class Text {
        private final StringBuilder value = new StringBuilder();
        private final List<Style> styles = new ArrayList<>();

        void append(int codePoint, Style style) {
            value.appendCodePoint(codePoint);
            while (styles.size() < value.length()) styles.add(style);
        }

        List<Component> lines(Font font, int width, boolean path) {
            String text = value.toString();
            BitSet breaks = path ? new BitSet() : lineBreaks(text);
            BreakIterator characters = BreakIterator.getCharacterInstance(ULocale.ROOT);
            characters.setText(text);
            List<Component> result = new ArrayList<>();
            int start = 0;
            int preferred = 0;
            float used = 0;
            float sinceBreak = 0;
            for (int i = characters.first(), end; (end = characters.next()) != BreakIterator.DONE; i = end) {
                if (text.charAt(i) == '\n' || text.charAt(i) == '\r') {
                    if (start < i || startsParagraph(text, start)) result.add(slice(text, start, i));
                    start = preferred = end;
                    used = sinceBreak = 0;
                    continue;
                }
                float advance = glyphWidth(font, text, i, end);
                if (i > start && used + advance > width) {
                    if (!path && text.charAt(i) == ' ') {
                        result.add(slice(text, start, i));
                        start = preferred = end;
                        used = sinceBreak = 0;
                        continue;
                    }
                    int cut = preferred > start && sinceBreak + advance <= width ? preferred : i;
                    int visibleEnd = cut;
                    if (!path && text.charAt(cut - 1) == ' ') visibleEnd--;
                    result.add(slice(text, start, visibleEnd));
                    start = preferred = cut;
                    used = cut == i ? 0 : sinceBreak;
                    sinceBreak = used;
                }
                used += advance;
                sinceBreak += advance;
                if (breaks.get(end) && !(end <= start + 2 && text.startsWith("- ", start))) {
                    preferred = end;
                    sinceBreak = 0;
                }
            }
            if (start < text.length() || startsParagraph(text, start)) {
                result.add(slice(text, start, text.length()));
            }
            return result;
        }

        private static boolean startsParagraph(String text, int start) {
            return start == 0 || text.charAt(start - 1) == '\n' || text.charAt(start - 1) == '\r';
        }

        private static BitSet lineBreaks(String text) {
            BitSet breaks = new BitSet();
            BreakIterator iterator = BreakIterator.getLineInstance(ULocale.CHINESE);
            iterator.setText(text);
            for (int i = iterator.first(); i != BreakIterator.DONE; i = iterator.next()) {
                breaks.set(i);
            }
            return breaks;
        }

        private float glyphWidth(Font font, String text, int start, int end) {
            float width = 0;
            for (int i = start; i < end; ) {
                int cp = text.codePointAt(i);
                width += font.getSplitter().stringWidth(FormattedCharSequence.codepoint(cp, styles.get(i)));
                i += Character.charCount(cp);
            }
            return width;
        }

        private Component slice(String text, int start, int end) {
            MutableComponent line = Component.empty();
            while (start < end) {
                Style style = styles.get(start);
                int next = start + 1;
                while (next < end && style.equals(styles.get(next))) next++;
                line.append(Component.literal(text.substring(start, next)).setStyle(style));
                start = next;
            }
            return line;
        }
    }
}
