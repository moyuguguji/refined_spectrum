package com.refinedspectrum.ink;

import com.refinedmods.refinedstorage.common.util.IdentifierUtil;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class InkAmountFormatter {
    private static final DecimalFormat FORMATTER = new DecimalFormat("#,###.###", DecimalFormatSymbols.getInstance(Locale.US));

    private InkAmountFormatter() {
    }

    public static String format(long amount) {
        return FORMATTER.format(amount);
    }

    public static String formatWithUnits(long amount) {
        return IdentifierUtil.formatWithUnits((double) amount);
    }
}
