import java.io.Console;
import java.nio.charset.Charset;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Scanner;

/**
 * 콘솔 입력을 받고 검증하는 클래스.
 * 잘못 입력하면 오류 메시지를 보여 주고 다시 입력받는다.
 */
public class ConsoleInput {

    /** 2026-02-30 같은 존재하지 않는 날짜를 거부하는 엄격한 형식 */
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

    private final Scanner scanner;

    public ConsoleInput() {
        // 콘솔의 문자 인코딩을 사용해야 Windows 등에서 한글 입력이 깨지지 않는다.
        Console console = System.console();
        Charset cs = (console != null) ? console.charset() : Charset.defaultCharset();
        this.scanner = new Scanner(System.in, cs);
    }

    /** 한 줄 입력 (앞뒤 공백 제거). 입력이 끝나면(EOF) NoSuchElementException 발생. */
    public String readLine(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    public int readInt(String prompt, int min, int max) {
        while (true) {
            String s = readLine(prompt);
            try {
                int v = Integer.parseInt(s);
                if (v >= min && v <= max) {
                    return v;
                }
                error(min + " ~ " + max + " 사이의 숫자를 입력하세요.");
            } catch (NumberFormatException e) {
                error("숫자를 입력하세요.");
            }
        }
    }

    /** 양의 정수 금액 입력 (쉼표 허용). allowEmpty면 Enter 시 null 반환. */
    public Long readAmount(String prompt, boolean allowEmpty) {
        while (true) {
            String s = readLine(prompt).replace(",", "").replace("원", "");
            if (s.isEmpty() && allowEmpty) {
                return null;
            }
            try {
                long v = Long.parseLong(s);
                if (v <= 0) {
                    error("금액은 0보다 커야 합니다.");
                } else if (v > Transaction.MAX_AMOUNT) {
                    error("금액은 " + Format.won(Transaction.MAX_AMOUNT) + " 이하여야 합니다.");
                } else {
                    return v;
                }
            } catch (NumberFormatException e) {
                error("금액은 숫자로 입력하세요. (예: 12000 또는 12,000)");
            }
        }
    }

    /** 0 이상 금액 (예산 입력용, 0 = 해제) */
    public long readNonNegativeAmount(String prompt) {
        while (true) {
            String s = readLine(prompt).replace(",", "").replace("원", "");
            try {
                long v = Long.parseLong(s);
                if (v >= 0 && v <= Transaction.MAX_AMOUNT) {
                    return v;
                }
                error("0 ~ " + Format.won(Transaction.MAX_AMOUNT) + " 사이로 입력하세요.");
            } catch (NumberFormatException e) {
                error("숫자로 입력하세요.");
            }
        }
    }

    /**
     * 날짜 입력 (YYYY-MM-DD).
     * emptyValue: Enter만 눌렀을 때 돌려줄 값 (오늘 날짜 또는 null=변경 안 함)
     */
    public LocalDate readDate(String prompt, LocalDate emptyValue, boolean allowEmpty) {
        while (true) {
            String s = readLine(prompt);
            if (s.isEmpty() && allowEmpty) {
                return emptyValue;
            }
            try {
                return LocalDate.parse(s, DATE);
            } catch (DateTimeParseException e) {
                error("날짜 형식이 올바르지 않거나 존재하지 않는 날짜입니다. (예: 2026-12-03)");
            }
        }
    }

    /** 연월 입력 (YYYY-MM). Enter = 이번 달 */
    public YearMonth readYearMonth(String prompt) {
        while (true) {
            String s = readLine(prompt);
            if (s.isEmpty()) {
                return YearMonth.now();
            }
            try {
                return YearMonth.parse(s);
            } catch (DateTimeParseException e) {
                error("연월 형식이 올바르지 않습니다. (예: 2026-12)");
            }
        }
    }

    /** 목록에서 번호로 하나 선택. allowEmpty면 Enter 시 null 반환. */
    public String choose(String title, List<String> options, boolean allowEmpty) {
        System.out.println(title);
        StringBuilder sb = new StringBuilder("  ");
        for (int i = 0; i < options.size(); i++) {
            sb.append(i + 1).append(") ").append(options.get(i)).append("  ");
        }
        System.out.println(sb.toString().stripTrailing());
        while (true) {
            String s = readLine(allowEmpty ? "번호 선택 (Enter=변경 안 함): " : "번호 선택: ");
            if (s.isEmpty() && allowEmpty) {
                return null;
            }
            try {
                int n = Integer.parseInt(s);
                if (n >= 1 && n <= options.size()) {
                    return options.get(n - 1);
                }
            } catch (NumberFormatException ignored) {
                // 아래 오류 메시지로 처리
            }
            error("1 ~ " + options.size() + " 사이의 번호를 입력하세요.");
        }
    }

    /** 메모 입력 (쉼표·길이 검사). allowEmpty면 Enter 시 null 반환(변경 안 함). */
    public String readMemo(String prompt, boolean keepIfEmpty) {
        while (true) {
            String s = readLine(prompt);
            if (s.isEmpty()) {
                return keepIfEmpty ? null : "";
            }
            if (s.contains(",")) {
                error("메모에는 쉼표(,)를 쓸 수 없습니다.");
            } else if (s.length() > Transaction.MAX_MEMO_LENGTH) {
                error("메모는 " + Transaction.MAX_MEMO_LENGTH + "자 이하로 입력하세요.");
            } else {
                return s;
            }
        }
    }

    public boolean readYesNo(String prompt) {
        while (true) {
            String s = readLine(prompt + " (y/n): ").toLowerCase();
            if (s.equals("y") || s.equals("yes") || s.equals("ㅛ")) {
                return true;
            }
            if (s.equals("n") || s.equals("no") || s.equals("ㅜ")) {
                return false;
            }
            error("y 또는 n을 입력하세요.");
        }
    }

    private void error(String msg) {
        System.out.println("  [입력 오류] " + msg);
    }
}
