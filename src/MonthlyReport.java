import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 한 달치 통계(수입·지출 합계, 카테고리별 지출, 예산 사용률)를 담는 클래스.
 * AccountBook이 계산해서 만들어 주고, 화면 출력용 문자열을 제공한다.
 */
public class MonthlyReport {

    private final YearMonth month;
    private final long totalIncome;
    private final long totalExpense;
    private final Map<String, Long> expenseByCategory; // 금액이 큰 순서로 정렬됨
    private final long budget;                         // 0이면 예산 미설정
    private final int count;

    public MonthlyReport(YearMonth month, long totalIncome, long totalExpense,
                         Map<String, Long> expenseByCategory, long budget, int count) {
        this.month = month;
        this.totalIncome = totalIncome;
        this.totalExpense = totalExpense;
        this.expenseByCategory = sortByValueDesc(expenseByCategory);
        this.budget = budget;
        this.count = count;
    }

    private static Map<String, Long> sortByValueDesc(Map<String, Long> src) {
        List<Map.Entry<String, Long>> entries = new ArrayList<>(src.entrySet());
        entries.sort(Map.Entry.<String, Long>comparingByValue().reversed());
        Map<String, Long> sorted = new LinkedHashMap<>();
        for (Map.Entry<String, Long> e : entries) {
            sorted.put(e.getKey(), e.getValue());
        }
        return Collections.unmodifiableMap(sorted);
    }

    public YearMonth getMonth() { return month; }
    public long getTotalIncome() { return totalIncome; }
    public long getTotalExpense() { return totalExpense; }
    public long getBalance() { return totalIncome - totalExpense; }
    public Map<String, Long> getExpenseByCategory() { return expenseByCategory; }
    public long getBudget() { return budget; }
    public int getCount() { return count; }

    /** 예산 사용률 (예산 미설정이면 -1) */
    public double getBudgetUsage() {
        return (budget > 0) ? (double) totalExpense / budget : -1;
    }

    /** 화면 출력용 보고서 */
    public String toText() {
        StringBuilder sb = new StringBuilder();
        sb.append("========== ").append(month).append(" 월별 통계 ==========\n");
        sb.append("내역 수   : ").append(count).append("건\n");
        sb.append("총 수입   : ").append(Format.won(totalIncome)).append('\n');
        sb.append("총 지출   : ").append(Format.won(totalExpense)).append('\n');
        sb.append("잔액      : ").append(getBalance() < 0 ? "-" : "")
          .append(Format.won(Math.abs(getBalance()))).append('\n');

        if (budget > 0) {
            double usage = getBudgetUsage();
            sb.append(String.format("예산 사용 : %s %.1f%% (%s / %s)%n",
                    Format.bar(usage, 20), usage * 100,
                    Format.won(totalExpense), Format.won(budget)));
            if (usage > 1.0) {
                sb.append("  ※ 예산을 ").append(Format.won(totalExpense - budget)).append(" 초과했습니다.\n");
            }
        } else {
            sb.append("예산 사용 : (예산 미설정)\n");
        }

        sb.append("---------- 카테고리별 지출 ----------\n");
        if (expenseByCategory.isEmpty()) {
            sb.append("  지출 내역이 없습니다.\n");
        } else {
            for (Map.Entry<String, Long> e : expenseByCategory.entrySet()) {
                double ratio = (double) e.getValue() / totalExpense;
                sb.append(String.format("  %-5s %s %5.1f%%  %s%n",
                        e.getKey(), Format.bar(ratio, 20), ratio * 100, Format.won(e.getValue())));
            }
        }
        sb.append("======================================");
        return sb.toString();
    }
}
