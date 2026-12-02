import java.time.LocalDate;
import java.util.List;

/** 지출 내역 */
public class Expense extends Transaction {

    public static final String TYPE_CODE = "EXPENSE";
    public static final List<String> CATEGORIES =
            List.of("식비", "카페", "교통", "주거", "통신", "쇼핑", "문화", "의료", "교육", "기타");

    public Expense(int id, LocalDate date, String category, long amount, String memo) {
        super(id, date, category, amount, memo);
    }

    @Override public String getTypeName() { return "지출"; }
    @Override public String getTypeCode() { return TYPE_CODE; }
    @Override public long getSignedAmount() { return -getAmount(); }
    @Override public List<String> getCategoryOptions() { return CATEGORIES; }
}
