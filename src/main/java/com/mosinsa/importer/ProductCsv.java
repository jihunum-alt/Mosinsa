package com.mosinsa.importer;

import com.mosinsa.product.Category;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 수집한 상품을 CSV 파일로 쓰고 읽기
 *   - UTF-8 + BOM : 엑셀에서 열어도 한글이 깨지지 않게
 *   - 쉼표, 따옴표, 줄바꿈이 들어간 값은 "..." 로 감싸고 " 는 "" 로 바꿈 (CSV 표준)
 */
public final class ProductCsv {

    static final String[] HEADER = {
            "category", "name", "brand", "price", "thumbnail_url",
            "mall_name", "source_product_id", "source_link"
    };

    private static final char BOM = '﻿';

    private ProductCsv() {
    }

    /** CSV 한 줄 = 상품 1개 */
    public record Row(Category category, String name, String brand, long price, String thumbnailUrl,
                      String mallName, String sourceProductId, String sourceLink) {
    }

    public static void write(Path file, List<Row> rows) throws IOException {
        Files.createDirectories(file.getParent());
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write(BOM);
            w.write(String.join(",", HEADER));
            w.write("\n");
            for (Row r : rows) {
                w.write(String.join(",",
                        escape(r.category().name()),
                        escape(r.name()),
                        escape(r.brand()),
                        String.valueOf(r.price()),
                        escape(r.thumbnailUrl()),
                        escape(r.mallName()),
                        escape(r.sourceProductId()),
                        escape(r.sourceLink())));
                w.write("\n");
            }
        }
    }

    public static List<Row> read(Path file) throws IOException {
        List<Row> rows = new ArrayList<>();
        try (BufferedReader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            List<List<String>> records = parse(r);
            for (int i = 1; i < records.size(); i++) {           // 0번은 헤더
                List<String> f = records.get(i);
                if (f.size() == 1 && f.get(0).isBlank()) continue; // 빈 줄
                if (f.size() != HEADER.length) {
                    throw new IOException((i + 1) + "번째 줄의 칸 수가 " + f.size() + "개입니다 (" + HEADER.length + "개여야 함)");
                }
                Category category = Category.from(f.get(0))
                        .orElseThrow(() -> new IOException("알 수 없는 카테고리: " + f.get(0)));
                rows.add(new Row(category, f.get(1), emptyToNull(f.get(2)), Long.parseLong(f.get(3)),
                        emptyToNull(f.get(4)), emptyToNull(f.get(5)), emptyToNull(f.get(6)), emptyToNull(f.get(7))));
            }
        }
        return rows;
    }

    static String escape(String value) {
        if (value == null) return "";
        boolean needsQuote = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        return needsQuote ? "\"" + value.replace("\"", "\"\"") + "\"" : value;
    }

    /** 따옴표로 감싼 값(쉼표, 줄바꿈 포함)까지 처리하는 CSV 파서 */
    private static List<List<String>> parse(BufferedReader reader) throws IOException {
        List<List<String>> records = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        boolean first = true;
        int c;
        while ((c = reader.read()) != -1) {
            char ch = (char) c;
            if (first) {
                first = false;
                if (ch == BOM) continue;
            }
            if (inQuotes) {
                if (ch == '"') {
                    reader.mark(1);
                    int next = reader.read();
                    if (next == '"') {
                        field.append('"');                  // "" → "
                    } else {
                        inQuotes = false;
                        if (next != -1) reader.reset();
                    }
                } else {
                    field.append(ch);
                }
            } else if (ch == '"') {
                inQuotes = true;
            } else if (ch == ',') {
                fields.add(field.toString());
                field.setLength(0);
            } else if (ch == '\n') {
                fields.add(field.toString());
                field.setLength(0);
                records.add(fields);
                fields = new ArrayList<>();
            } else if (ch != '\r') {
                field.append(ch);
            }
        }
        if (field.length() > 0 || !fields.isEmpty()) {
            fields.add(field.toString());
            records.add(fields);
        }
        return records;
    }

    private static String emptyToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
