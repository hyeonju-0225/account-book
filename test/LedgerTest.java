import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * 외부 라이브러리 없이 실행하는 간단한 자동 테스트.
 * 실행: java -cp out LedgerTest
 */
public class LedgerTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        System.out.println("===== 가계부 자동 테스트 =====");
        run("T01 수입·지출 등록과 번호 자동 증가", LedgerTest::testAdd);
        run("T02 번호로 조회", LedgerTest::testFind);
        run("T03 없는 번호 조회 시 예외", LedgerTest::testNotFound);
        run("T04 내역 수정 (일부 항목만)", LedgerTest::testUpdate);
        run("T05 잘못된 값으로 수정 시 원래 값 유지", LedgerTest::testUpdateRollback);
        run("T06 내역 삭제", LedgerTest::testDelete);
        run("T07 0원·음수·한도 초과 금액 거부", LedgerTest::testInvalidAmount);
        run("T08 메모 쉼표 거부", LedgerTest::testMemoComma);
        run("T09 카테고리·키워드·기간 검색", LedgerTest::testSearch);
        run("T10 월별 통계 계산", LedgerTest::testMonthlyReport);
        run("T11 날짜순 정렬", LedgerTest::testSort);
        run("T12 저장 후 다시 불러오기", LedgerTest::testSaveLoad);
        run("T13 손상된 줄은 건너뛰고 나머지 불러오기", LedgerTest::testCorruptedFile);
        run("T14 파일이 없으면 빈 가계부로 시작", LedgerTest::testMissingFile);
        run("T15 불러온 뒤 새 번호가 겹치지 않음", LedgerTest::testNextIdAfterLoad);
        run("T16 예산 사용률·초과 계산", LedgerTest::testBudget);

        System.out.println("------------------------------");
        System.out.println("결과: 통과 " + passed + "개 / 실패 " + failed + "개");
        if (failed > 0) {
            System.exit(1);
        }
    }

    // ---------------- 테스트 ----------------

    static void testAdd() {
        AccountBook b = new AccountBook();
        Transaction a = b.add(true, d("2026-12-01"), "용돈", 400000, "용돈");
        Transaction c = b.add(false, d("2026-12-02"), "식비", 8000, "학식");
        check(a.getId() == 1 && c.getId() == 2, "번호가 1, 2여야 함");
        check(a instanceof Income && c instanceof Expense, "유형이 맞아야 함");
        check(b.getTotalBalance() == 392000, "잔액 392,000원이어야 함");
    }

    static void testFind() throws Exception {
        AccountBook b = sample();
        check(b.findById(2).getCategory().equals("식비"), "2번은 식비");
    }

    static void testNotFound() {
        AccountBook b = sample();
        try {
            b.findById(999);
            check(false, "예외가 발생해야 함");
        } catch (TransactionNotFoundException e) {
            check(e.getMessage().contains("999"), "메시지에 번호 포함");
        }
    }

    static void testUpdate() throws Exception {
        AccountBook b = sample();
        b.update(2, null, null, 9500L, null); // 금액만 수정
        Transaction t = b.findById(2);
        check(t.getAmount() == 9500, "금액 변경");
        check(t.getCategory().equals("식비") && t.getMemo().equals("학식"), "나머지는 그대로");
    }

    static void testUpdateRollback() throws Exception {
        AccountBook b = sample();
        try {
            b.update(2, d("2026-12-31"), null, -1L, null); // 날짜는 정상, 금액은 잘못됨
            check(false, "예외가 발생해야 함");
        } catch (IllegalArgumentException e) {
            Transaction t = b.findById(2);
            check(t.getDate().equals(d("2026-12-02")) && t.getAmount() == 8000, "원래 값 유지");
        }
    }

    static void testDelete() throws Exception {
        AccountBook b = sample();
        b.delete(2);
        check(b.size() == 3, "3건 남음");
        try {
            b.findById(2);
            check(false, "삭제된 번호는 조회되면 안 됨");
        } catch (TransactionNotFoundException e) {
            // 정상
        }
    }

    static void testInvalidAmount() {
        AccountBook b = new AccountBook();
        for (long bad : new long[]{0, -100, Transaction.MAX_AMOUNT + 1}) {
            try {
                b.add(false, d("2026-12-01"), "식비", bad, "");
                check(false, bad + "원은 거부되어야 함");
            } catch (IllegalArgumentException e) {
                // 정상
            }
        }
        check(b.size() == 0, "잘못된 내역은 추가되지 않음");
    }

    static void testMemoComma() {
        AccountBook b = new AccountBook();
        try {
            b.add(false, d("2026-12-01"), "식비", 1000, "a,b");
            check(false, "쉼표 메모는 거부되어야 함");
        } catch (IllegalArgumentException e) {
            check(b.size() == 0, "추가되지 않음");
        }
    }

    static void testSearch() {
        AccountBook b = sample();
        check(b.searchByCategory("식비").size() == 2, "식비 2건");
        check(b.searchByKeyword("학식").size() == 1, "'학식' 1건");
        check(b.searchByKeyword("   ").isEmpty(), "빈 키워드는 결과 없음");
        check(b.searchByPeriod(d("2026-11-01"), d("2026-11-30")).size() == 1, "11월 1건");
        try {
            b.searchByPeriod(d("2026-12-31"), d("2026-12-01"));
            check(false, "시작일 > 종료일은 예외");
        } catch (IllegalArgumentException e) {
            // 정상
        }
    }

    static void testMonthlyReport() {
        AccountBook b = sample();
        MonthlyReport r = b.getMonthlyReport(YearMonth.of(2026, 12));
        check(r.getTotalIncome() == 400000, "12월 수입 400,000");
        check(r.getTotalExpense() == 20000, "12월 지출 20,000");
        check(r.getBalance() == 380000, "12월 잔액 380,000");
        check(r.getExpenseByCategory().get("식비") == 20000, "식비 합계 20,000");
        check(r.getCount() == 3, "12월 3건");
    }

    static void testSort() {
        AccountBook b = new AccountBook();
        b.add(false, d("2026-12-05"), "식비", 1000, "");
        b.add(false, d("2026-12-01"), "식비", 1000, "");
        List<Transaction> all = b.getAll();
        check(all.get(0).getDate().equals(d("2026-12-01")), "이른 날짜가 먼저");
    }

    static void testSaveLoad() throws Exception {
        Path dir = Files.createTempDirectory("ledger");
        try {
            AccountBook b = sample();
            b.setMonthlyBudget(300000);
            FileManager fm = new FileManager(dir);
            fm.save(b);

            AccountBook loaded = new AccountBook();
            List<String> warnings = new FileManager(dir).load(loaded);
            check(warnings.isEmpty(), "경고 없음");
            check(loaded.size() == b.size(), "건수 동일");
            check(loaded.getTotalBalance() == b.getTotalBalance(), "잔액 동일");
            check(loaded.getMonthlyBudget() == 300000, "예산 복원");
            check(loaded.findById(4).getMemo().isEmpty(), "빈 메모 유지");
        } finally {
            deleteDir(dir);
        }
    }

    static void testCorruptedFile() throws Exception {
        Path dir = Files.createTempDirectory("ledger");
        try {
            Files.writeString(dir.resolve("transactions.csv"), String.join("\n",
                    "id,type,date,category,amount,memo",
                    "1,EXPENSE,2026-12-01,식비,8000,학식",
                    "2,EXPENSE,2026-13-01,식비,8000,잘못된 날짜",
                    "3,EXPENSE,2026-12-02,식비,abc,잘못된 금액",
                    "4,UNKNOWN,2026-12-02,식비,1000,잘못된 유형",
                    "5,EXPENSE,2026-12-02,식비",
                    "1,INCOME,2026-12-03,용돈,1000,중복 번호",
                    "6,INCOME,2026-12-03,용돈,1000,정상"), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("budget.txt"), "abc", StandardCharsets.UTF_8);

            AccountBook b = new AccountBook();
            List<String> warnings = new FileManager(dir).load(b);
            check(b.size() == 2, "정상 2건만 불러옴 (실제 " + b.size() + ")");
            check(warnings.size() == 6, "경고 6개 (손상 5줄 + 예산) (실제 " + warnings.size() + ")");
            check(b.getMonthlyBudget() == 0, "잘못된 예산은 0");
        } finally {
            deleteDir(dir);
        }
    }

    static void testMissingFile() throws Exception {
        Path dir = Files.createTempDirectory("ledger");
        try {
            AccountBook b = new AccountBook();
            List<String> warnings = new FileManager(dir.resolve("없는폴더")).load(b);
            check(b.size() == 0 && warnings.size() == 1, "빈 가계부 + 안내 1개");
        } finally {
            deleteDir(dir);
        }
    }

    static void testNextIdAfterLoad() throws Exception {
        AccountBook b = new AccountBook();
        b.addLoaded(FileManager.parseLine("7,EXPENSE,2026-12-01,식비,1000,"));
        Transaction t = b.add(false, d("2026-12-02"), "식비", 1000, "");
        check(t.getId() == 8, "다음 번호는 8");
    }

    static void testBudget() {
        AccountBook b = sample();
        b.setMonthlyBudget(15000);
        MonthlyReport r = b.getMonthlyReport(YearMonth.of(2026, 12));
        check(Math.abs(r.getBudgetUsage() - 20000.0 / 15000) < 1e-9, "사용률 133%");
        check(r.toText().contains("초과"), "초과 문구 출력");
        try {
            b.setMonthlyBudget(-1);
            check(false, "음수 예산 거부");
        } catch (IllegalArgumentException e) {
            // 정상
        }
    }

    // ---------------- 도우미 ----------------

    /** 테스트용 샘플: 11월 지출 1건, 12월 수입 1건·지출 2건 */
    static AccountBook sample() {
        AccountBook b = new AccountBook();
        b.add(true, d("2026-12-01"), "용돈", 400000, "12월 용돈");
        b.add(false, d("2026-12-02"), "식비", 8000, "학식");
        b.add(false, d("2026-11-20"), "교통", 55000, "교통카드");
        b.add(false, d("2026-12-03"), "식비", 12000, "");
        return b;
    }

    static LocalDate d(String s) {
        return LocalDate.parse(s);
    }

    static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }

    interface TestCase {
        void run() throws Exception;
    }

    static void run(String name, TestCase test) {
        try {
            test.run();
            passed++;
            System.out.println("[PASS] " + name);
        } catch (Throwable e) {
            failed++;
            System.out.println("[FAIL] " + name + " → " + e);
        }
    }

    static void deleteDir(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }
}
