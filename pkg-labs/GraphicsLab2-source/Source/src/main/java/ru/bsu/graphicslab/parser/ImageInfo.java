package ru.bsu.graphicslab.parser;

import java.util.List;

public record ImageInfo(String format, long width, long height, Double dpiX, Double dpiY,
                        Integer depth, String compression, String details, List<QuantizationTable> tables) {
    public ImageInfo(String format, long width, long height, Double dpiX, Double dpiY,
                     Integer depth, String compression, String details) {
        this(format, width, height, dpiX, dpiY, depth, compression, details, List.of());
    }

    public record QuantizationTable(int id, int bits, int[] values, String components) {
    }
}
