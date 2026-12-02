import java.text.DecimalFormat;

/** 금액 표시 형식 등 출력용 도우미 (객체 생성 불필요) */
public final class Format {

    private static final DecimalFormat WON = new DecimalFormat("#,##0");

    private Format() { }

    /** 12345 → "12,345원" */
    public static String won(long amount) {
        return WON.format(amount) + "원";
    }

    /** 비율(0~1)을 길이 width의 막대로 표시 */
    public static String bar(double ratio, int width) {
        int filled = (int) Math.round(Math.max(0, Math.min(1, ratio)) * width);
        return "■".repeat(filled) + "□".repeat(width - filled);
    }
}
