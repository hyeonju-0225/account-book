import java.time.LocalDate;
import java.util.List;

/** 수입 내역 */
public class Income extends Transaction {

    public static final String TYPE_CODE = "INCOME";
    public static final List<String> CATEGORIES =
            List.of("급여", "용돈", "아르바이트", "장학금", "부수입", "기타");

    public Income(int id, LocalDate date, String category, long amount, String memo) {
        super(id, date, category, amount, memo);
    }

    @Override public String getTypeName() { return "수입"; }
    @Override public String getTypeCode() { return TYPE_CODE; }
    @Override public long getSignedAmount() { return getAmount(); }
    @Override public List<String> getCategoryOptions() { return CATEGORIES; }
}
