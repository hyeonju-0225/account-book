import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * 가계부 데이터를 관리하는 클래스 (등록·조회·수정·삭제·검색·통계).
 * 화면 입출력은 하지 않고 데이터 처리만 담당한다.
 */
public class AccountBook {

    private final List<Transaction> transactions = new ArrayList<>(); // 전체 내역
    private final Map<Integer, Transaction> idIndex = new HashMap<>(); // 번호 → 내역 (빠른 조회)
    private int nextId = 1;
    private long monthlyBudget = 0; // 월 지출 예산 (0 = 미설정)

    // ================= 등록 =================

    /** 새 내역을 만들어 추가한다. isIncome이 true면 수입, false면 지출. */
    public Transaction add(boolean isIncome, LocalDate date, String category, long amount, String memo) {
        Transaction t = isIncome
                ? new Income(nextId, date, category, amount, memo)
                : new Expense(nextId, date, category, amount, memo);
        insert(t);
        return t;
    }

    /** 파일에서 읽은 내역을 원래 번호 그대로 추가한다. */
    public void addLoaded(Transaction t) {
        if (idIndex.containsKey(t.getId())) {
            throw new IllegalArgumentException("중복된 번호입니다: " + t.getId());
        }
        insert(t);
    }

    private void insert(Transaction t) {
        transactions.add(t);
        idIndex.put(t.getId(), t);
        nextId = Math.max(nextId, t.getId() + 1); // 다음 번호가 겹치지 않도록
    }

    // ================= 조회 =================

    public Transaction findById(int id) throws TransactionNotFoundException {
        Transaction t = idIndex.get(id);
        if (t == null) {
            throw new TransactionNotFoundException(id);
        }
        return t;
    }

    /** 전체 내역 (날짜순 정렬된 복사본) */
    public List<Transaction> getAll() {
        List<Transaction> copy = new ArrayList<>(transactions);
        Collections.sort(copy);
        return copy;
    }

    public List<Transaction> getByMonth(YearMonth month) {
        List<Transaction> result = new ArrayList<>();
        for (Transaction t : getAll()) {
            if (YearMonth.from(t.getDate()).equals(month)) {
                result.add(t);
            }
        }
        return result;
    }

    public int size() { return transactions.size(); }

    /** 내역이 있는 모든 달 (오름차순) */
    public List<YearMonth> getMonths() {
        TreeSet<YearMonth> months = new TreeSet<>();
        for (Transaction t : transactions) {
            months.add(YearMonth.from(t.getDate()));
        }
        return new ArrayList<>(months);
    }

    // ================= 수정 =================

    /** null인 항목은 바꾸지 않는다. 값이 잘못되면 아무것도 바꾸지 않고 예외를 던진다. */
    public void update(int id, LocalDate date, String category, Long amount, String memo)
            throws TransactionNotFoundException {
        Transaction t = findById(id);
        // 검증을 먼저 모두 통과해야 실제로 반영 (일부만 바뀌는 문제 방지)
        Transaction check = (t instanceof Income)
                ? new Income(t.getId(), date != null ? date : t.getDate(),
                        category != null ? category : t.getCategory(),
                        amount != null ? amount : t.getAmount(),
                        memo != null ? memo : t.getMemo())
                : new Expense(t.getId(), date != null ? date : t.getDate(),
                        category != null ? category : t.getCategory(),
                        amount != null ? amount : t.getAmount(),
                        memo != null ? memo : t.getMemo());
        t.setDate(check.getDate());
        t.setCategory(check.getCategory());
        t.setAmount(check.getAmount());
        t.setMemo(check.getMemo());
    }

    // ================= 삭제 =================

    public Transaction delete(int id) throws TransactionNotFoundException {
        Transaction t = findById(id);
        transactions.remove(t);
        idIndex.remove(id);
        return t;
    }

    // ================= 검색 =================

    public List<Transaction> searchByCategory(String category) {
        List<Transaction> result = new ArrayList<>();
        for (Transaction t : getAll()) {
            if (t.getCategory().equals(category)) {
                result.add(t);
            }
        }
        return result;
    }

    /** 메모에 키워드가 포함된 내역 (대소문자 무시) */
    public List<Transaction> searchByKeyword(String keyword) {
        String k = keyword.trim().toLowerCase();
        List<Transaction> result = new ArrayList<>();
        if (k.isEmpty()) {
            return result;
        }
        for (Transaction t : getAll()) {
            if (t.getMemo().toLowerCase().contains(k)) {
                result.add(t);
            }
        }
        return result;
    }

    /** 기간 검색 (start, end 포함) */
    public List<Transaction> searchByPeriod(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("시작일이 종료일보다 늦습니다.");
        }
        List<Transaction> result = new ArrayList<>();
        for (Transaction t : getAll()) {
            if (!t.getDate().isBefore(start) && !t.getDate().isAfter(end)) {
                result.add(t);
            }
        }
        return result;
    }

    // ================= 통계 =================

    public MonthlyReport getMonthlyReport(YearMonth month) {
        long income = 0;
        long expense = 0;
        Map<String, Long> byCategory = new HashMap<>();
        List<Transaction> list = getByMonth(month);
        for (Transaction t : list) {
            if (t instanceof Income) {
                income += t.getAmount();
            } else {
                expense += t.getAmount();
                byCategory.merge(t.getCategory(), t.getAmount(), Long::sum);
            }
        }
        return new MonthlyReport(month, income, expense, byCategory, monthlyBudget, list.size());
    }

    /** 해당 달 지출 합계 */
    public long getMonthlyExpense(YearMonth month) {
        return getMonthlyReport(month).getTotalExpense();
    }

    /** 전체 잔액 (모든 수입 - 모든 지출) */
    public long getTotalBalance() {
        long sum = 0;
        for (Transaction t : transactions) {
            sum += t.getSignedAmount();
        }
        return sum;
    }

    // ================= 예산 =================

    public long getMonthlyBudget() { return monthlyBudget; }

    public void setMonthlyBudget(long budget) {
        if (budget < 0 || budget > Transaction.MAX_AMOUNT) {
            throw new IllegalArgumentException("예산은 0 ~ " + Format.won(Transaction.MAX_AMOUNT) + " 사이여야 합니다.");
        }
        this.monthlyBudget = budget;
    }
}
