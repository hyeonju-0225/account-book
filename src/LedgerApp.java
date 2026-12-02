import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * 콘솔 메뉴 화면을 담당하는 클래스.
 * 사용자 입력은 ConsoleInput, 데이터 처리는 AccountBook, 파일은 FileManager에 맡긴다.
 */
public class LedgerApp {

    private final AccountBook book = new AccountBook();
    private final FileManager fileManager;
    private final ConsoleInput in = new ConsoleInput();

    public LedgerApp(Path dataDir) {
        this.fileManager = new FileManager(dataDir);
    }

    public void run() {
        System.out.println("======================================");
        System.out.println("        나의 가계부 (Java Console)      ");
        System.out.println("======================================");
        loadData();

        try {
            boolean running = true;
            while (running) {
                printMenu();
                int menu = in.readInt("메뉴 선택: ", 0, 8);
                System.out.println();
                switch (menu) {
                    case 1 -> addTransaction();
                    case 2 -> listTransactions();
                    case 3 -> updateTransaction();
                    case 4 -> deleteTransaction();
                    case 5 -> search();
                    case 6 -> showMonthlyReport();
                    case 7 -> showMonthlyTrend();
                    case 8 -> setBudget();
                    case 0 -> running = false;
                    default -> { } // readInt가 범위를 검사하므로 도달하지 않음
                }
                System.out.println();
            }
        } catch (NoSuchElementException e) {
            // 입력 스트림이 끝난 경우 (Ctrl+D / Ctrl+Z 등) → 저장 후 정상 종료
            System.out.println("\n입력이 종료되었습니다.");
        }
        saveData();
        System.out.println("가계부를 종료합니다. 안녕히 가세요!");
    }

    private void printMenu() {
        System.out.println("--------------- 메뉴 ---------------");
        System.out.println(" 1. 내역 등록        2. 내역 조회");
        System.out.println(" 3. 내역 수정        4. 내역 삭제");
        System.out.println(" 5. 내역 검색        6. 월별 통계");
        System.out.println(" 7. 월별 추이        8. 월 예산 설정");
        System.out.println(" 0. 저장 후 종료");
        System.out.println("------------------------------------");
        System.out.println(" 현재 " + book.size() + "건 | 전체 잔액 " + signedWon(book.getTotalBalance()));
    }

    // ================= 1. 등록 =================
    private void addTransaction() {
        System.out.println("[내역 등록]");
        boolean isIncome = in.choose("유형:", List.of("수입", "지출"), false).equals("수입");
        LocalDate date = in.readDate("날짜 (YYYY-MM-DD, Enter=오늘): ", LocalDate.now(), true);
        String category = in.choose("카테고리:", isIncome ? Income.CATEGORIES : Expense.CATEGORIES, false);
        long amount = in.readAmount("금액: ", false);
        String memo = in.readMemo("메모 (Enter=생략): ", false);

        Transaction t = book.add(isIncome, date, category, amount, memo);
        System.out.println("등록 완료: " + t);
        if (!isIncome) {
            checkBudget(YearMonth.from(date));
        }
        saveData();
    }

    /** 지출 등록 후 예산 80% 이상 / 초과 시 경고 */
    private void checkBudget(YearMonth month) {
        long budget = book.getMonthlyBudget();
        if (budget <= 0) {
            return;
        }
        long spent = book.getMonthlyExpense(month);
        double usage = (double) spent / budget;
        if (usage > 1.0) {
            System.out.printf("  ※ [예산 초과] %s 지출 %s → 예산 %s을 %s 초과했습니다!%n",
                    month, Format.won(spent), Format.won(budget), Format.won(spent - budget));
        } else if (usage >= 0.8) {
            System.out.printf("  ※ [예산 주의] %s 예산의 %.1f%%를 사용했습니다. (남은 예산 %s)%n",
                    month, usage * 100, Format.won(budget - spent));
        }
    }

    // ================= 2. 조회 =================
    private void listTransactions() {
        System.out.println("[내역 조회]");
        int mode = in.readInt("1) 전체  2) 월별 : ", 1, 2);
        if (mode == 1) {
            printList("전체 내역", book.getAll());
        } else {
            YearMonth m = in.readYearMonth("연월 (YYYY-MM, Enter=이번 달): ");
            printList(m + " 내역", book.getByMonth(m));
        }
    }

    // ================= 3. 수정 =================
    private void updateTransaction() {
        System.out.println("[내역 수정]");
        if (book.size() == 0) {
            System.out.println("수정할 내역이 없습니다.");
            return;
        }
        int id = in.readInt("수정할 번호: ", 1, Integer.MAX_VALUE);
        try {
            Transaction t = book.findById(id);
            System.out.println("현재: " + t);
            System.out.println("※ 바꾸지 않을 항목은 Enter를 누르세요.");
            LocalDate date = in.readDate("새 날짜 (YYYY-MM-DD): ", null, true);
            String category = in.choose("새 카테고리:", t.getCategoryOptions(), true);
            Long amount = in.readAmount("새 금액: ", true);
            String memo = in.readMemo("새 메모: ", true);

            book.update(id, date, category, amount, memo);
            System.out.println("수정 완료: " + book.findById(id));
            if (t instanceof Expense) {
                checkBudget(YearMonth.from(t.getDate()));
            }
            saveData();
        } catch (TransactionNotFoundException e) {
            System.out.println("[오류] " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.out.println("[오류] 수정하지 못했습니다: " + e.getMessage());
        }
    }

    // ================= 4. 삭제 =================
    private void deleteTransaction() {
        System.out.println("[내역 삭제]");
        if (book.size() == 0) {
            System.out.println("삭제할 내역이 없습니다.");
            return;
        }
        int id = in.readInt("삭제할 번호: ", 1, Integer.MAX_VALUE);
        try {
            Transaction t = book.findById(id);
            System.out.println("대상: " + t);
            if (in.readYesNo("정말 삭제할까요?")) {
                book.delete(id);
                System.out.println("삭제했습니다.");
                saveData();
            } else {
                System.out.println("삭제를 취소했습니다.");
            }
        } catch (TransactionNotFoundException e) {
            System.out.println("[오류] " + e.getMessage());
        }
    }

    // ================= 5. 검색 =================
    private void search() {
        System.out.println("[내역 검색]");
        int mode = in.readInt("1) 카테고리  2) 메모 키워드  3) 기간 : ", 1, 3);
        switch (mode) {
            case 1 -> {
                boolean isIncome = in.choose("유형:", List.of("수입", "지출"), false).equals("수입");
                String c = in.choose("카테고리:", isIncome ? Income.CATEGORIES : Expense.CATEGORIES, false);
                printList("카테고리 '" + c + "' 검색 결과", book.searchByCategory(c));
            }
            case 2 -> {
                String k = in.readLine("키워드: ");
                if (k.isEmpty()) {
                    System.out.println("[오류] 키워드가 비어 있습니다.");
                    return;
                }
                printList("메모 '" + k + "' 검색 결과", book.searchByKeyword(k));
            }
            default -> {
                LocalDate s = in.readDate("시작일 (YYYY-MM-DD): ", null, false);
                LocalDate e = in.readDate("종료일 (YYYY-MM-DD): ", null, false);
                try {
                    printList(s + " ~ " + e + " 검색 결과", book.searchByPeriod(s, e));
                } catch (IllegalArgumentException ex) {
                    System.out.println("[오류] " + ex.getMessage());
                }
            }
        }
    }

    // ================= 6. 월별 통계 =================
    private void showMonthlyReport() {
        YearMonth m = in.readYearMonth("통계를 볼 연월 (YYYY-MM, Enter=이번 달): ");
        MonthlyReport r = book.getMonthlyReport(m);
        if (r.getCount() == 0) {
            System.out.println(m + "에는 내역이 없습니다.");
            return;
        }
        System.out.println(r.toText());
    }

    // ================= 7. 월별 추이 =================
    private void showMonthlyTrend() {
        List<YearMonth> months = book.getMonths();
        if (months.isEmpty()) {
            System.out.println("내역이 없습니다.");
            return;
        }
        long max = 1;
        for (YearMonth m : months) {
            MonthlyReport r = book.getMonthlyReport(m);
            max = Math.max(max, Math.max(r.getTotalIncome(), r.getTotalExpense()));
        }
        System.out.println("============ 월별 수입·지출 추이 ============");
        for (YearMonth m : months) {
            MonthlyReport r = book.getMonthlyReport(m);
            System.out.printf("%s 수입 %s %s%n", m,
                    Format.bar((double) r.getTotalIncome() / max, 15), Format.won(r.getTotalIncome()));
            System.out.printf("        지출 %s %s  (잔액 %s)%n",
                    Format.bar((double) r.getTotalExpense() / max, 15), Format.won(r.getTotalExpense()),
                    signedWon(r.getBalance()));
        }
        System.out.println("=============================================");
    }

    // ================= 8. 예산 =================
    private void setBudget() {
        long cur = book.getMonthlyBudget();
        System.out.println("[월 예산 설정] 현재: " + (cur > 0 ? Format.won(cur) : "미설정"));
        long budget = in.readNonNegativeAmount("새 월 예산 (0 = 해제): ");
        book.setMonthlyBudget(budget);
        System.out.println(budget > 0 ? "월 예산을 " + Format.won(budget) + "으로 설정했습니다." : "예산을 해제했습니다.");
        saveData();
    }

    // ================= 공통 =================
    private void printList(String title, List<Transaction> list) {
        System.out.println("---- " + title + " (" + list.size() + "건) ----");
        if (list.isEmpty()) {
            System.out.println("  해당하는 내역이 없습니다.");
            return;
        }
        long sum = 0;
        for (Transaction t : list) {
            System.out.println(t);
            sum += t.getSignedAmount();
        }
        System.out.println("  합계(수입-지출): " + signedWon(sum));
    }

    private static String signedWon(long v) {
        return (v < 0 ? "-" : "") + Format.won(Math.abs(v));
    }

    private void loadData() {
        try {
            List<String> warnings = fileManager.load(book);
            for (String w : warnings) {
                System.out.println("[알림] " + w);
            }
            System.out.println(book.size() + "건의 내역을 불러왔습니다. (" + fileManager.getDataFile() + ")");
        } catch (IOException e) {
            System.out.println("[오류] 파일을 읽지 못했습니다: " + e.getMessage());
            System.out.println("       빈 가계부로 시작합니다.");
        }
        System.out.println();
    }

    private void saveData() {
        try {
            fileManager.save(book);
        } catch (IOException e) {
            System.out.println("[오류] 저장에 실패했습니다: " + e.getMessage());
        }
    }
}
