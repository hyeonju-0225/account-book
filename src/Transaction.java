import java.time.LocalDate;
import java.util.List;

/**
 * 가계부 내역 한 건을 나타내는 추상 클래스.
 * 수입(Income)과 지출(Expense)의 공통 필드와 기능을 정의한다.
 */
public abstract class Transaction implements CsvConvertible, Comparable<Transaction> {

    /** 한 건당 허용하는 최대 금액 (10억 원) */
    public static final long MAX_AMOUNT = 1_000_000_000L;
    /** 메모 최대 길이 */
    public static final int MAX_MEMO_LENGTH = 50;

    private final int id;          // 고유 번호 (변경 불가)
    private LocalDate date;        // 날짜
    private String category;       // 카테고리
    private long amount;           // 금액 (항상 양수)
    private String memo;           // 메모

    protected Transaction(int id, LocalDate date, String category, long amount, String memo) {
        if (id <= 0) {
            throw new IllegalArgumentException("번호는 1 이상이어야 합니다.");
        }
        this.id = id;
        setDate(date);
        setCategory(category);
        setAmount(amount);
        setMemo(memo);
    }

    /** "수입" 또는 "지출" */
    public abstract String getTypeName();

    /** CSV 저장용 유형 코드 (INCOME / EXPENSE) */
    public abstract String getTypeCode();

    /** 잔액 계산용 부호 있는 금액 (수입 +, 지출 -) */
    public abstract long getSignedAmount();

    /** 이 유형에서 선택할 수 있는 카테고리 목록 */
    public abstract List<String> getCategoryOptions();

    // ---------- getter ----------
    public int getId() { return id; }
    public LocalDate getDate() { return date; }
    public String getCategory() { return category; }
    public long getAmount() { return amount; }
    public String getMemo() { return memo; }

    // ---------- setter (값 검증 포함) ----------
    public final void setDate(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("날짜가 비어 있습니다.");
        }
        this.date = date;
    }

    public final void setCategory(String category) {
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("카테고리가 비어 있습니다.");
        }
        this.category = category.trim();
    }

    public final void setAmount(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("금액은 0보다 커야 합니다.");
        }
        if (amount > MAX_AMOUNT) {
            throw new IllegalArgumentException("금액은 " + Format.won(MAX_AMOUNT) + " 이하여야 합니다.");
        }
        this.amount = amount;
    }

    public final void setMemo(String memo) {
        String m = (memo == null) ? "" : memo.trim();
        if (m.contains(",") || m.contains("\n") || m.contains("\r")) {
            throw new IllegalArgumentException("메모에는 쉼표(,)나 줄바꿈을 쓸 수 없습니다.");
        }
        if (m.length() > MAX_MEMO_LENGTH) {
            throw new IllegalArgumentException("메모는 " + MAX_MEMO_LENGTH + "자 이하로 입력하세요.");
        }
        this.memo = m;
    }

    /** 형식: id,유형,날짜,카테고리,금액,메모 */
    @Override
    public String toCsv() {
        return id + "," + getTypeCode() + "," + date + "," + category + "," + amount + "," + memo;
    }

    /** 날짜순 → 같은 날짜면 번호순으로 정렬 */
    @Override
    public int compareTo(Transaction other) {
        int c = this.date.compareTo(other.date);
        return (c != 0) ? c : Integer.compare(this.id, other.id);
    }

    @Override
    public String toString() {
        String sign = (getSignedAmount() >= 0) ? "+" : "-";
        return String.format("[%3d] %s | %s | %-5s | %s%s | %s",
                id, date, getTypeName(), category, sign, Format.won(amount),
                memo.isEmpty() ? "-" : memo);
    }
}
