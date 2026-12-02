import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * 가계부 데이터를 CSV/TXT 파일로 저장하고 불러오는 클래스.
 *  - transactions.csv : 내역 (id,type,date,category,amount,memo)
 *  - budget.txt       : 월 예산 (숫자 한 줄)
 */
public class FileManager {

    private static final String HEADER = "id,type,date,category,amount,memo";

    private final Path dataFile;
    private final Path budgetFile;

    public FileManager(Path dataDir) {
        this.dataFile = dataDir.resolve("transactions.csv");
        this.budgetFile = dataDir.resolve("budget.txt");
    }

    public Path getDataFile() { return dataFile; }

    /**
     * 파일에서 데이터를 읽어 book에 넣는다.
     * 형식이 잘못된 줄은 건너뛰고, 그 내용을 경고 목록으로 돌려준다.
     * 파일이 없으면 빈 가계부로 시작한다 (예외 아님).
     */
    public List<String> load(AccountBook book) throws IOException {
        List<String> warnings = new ArrayList<>();

        if (Files.exists(dataFile)) {
            try (BufferedReader reader = Files.newBufferedReader(dataFile, StandardCharsets.UTF_8)) {
                String line;
                int lineNo = 0;
                while ((line = reader.readLine()) != null) {
                    lineNo++;
                    if (line.isBlank() || (lineNo == 1 && line.startsWith("id,"))) {
                        continue; // 빈 줄, 헤더 건너뜀
                    }
                    try {
                        book.addLoaded(parseLine(line));
                    } catch (IllegalArgumentException | DateTimeParseException e) {
                        warnings.add(lineNo + "번째 줄 건너뜀 (" + e.getMessage() + "): " + line);
                    }
                }
            }
        } else {
            warnings.add("데이터 파일이 없어 빈 가계부로 시작합니다: " + dataFile);
        }

        if (Files.exists(budgetFile)) {
            String text = Files.readString(budgetFile, StandardCharsets.UTF_8).trim();
            try {
                book.setMonthlyBudget(text.isEmpty() ? 0 : Long.parseLong(text));
            } catch (IllegalArgumentException e) { // NumberFormatException 포함
                warnings.add("예산 파일 형식이 잘못되어 예산을 0(미설정)으로 둡니다: " + text);
            }
        }
        return warnings;
    }

    /** CSV 한 줄 → Transaction 객체 */
    static Transaction parseLine(String line) {
        String[] f = line.split(",", -1); // 빈 메모도 유지
        if (f.length != 6) {
            throw new IllegalArgumentException("항목 수가 6개가 아님");
        }
        int id;
        long amount;
        try {
            id = Integer.parseInt(f[0].trim());
            amount = Long.parseLong(f[4].trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("번호 또는 금액이 숫자가 아님");
        }
        LocalDate date = LocalDate.parse(f[2].trim());
        String type = f[1].trim();
        if (Income.TYPE_CODE.equals(type)) {
            return new Income(id, date, f[3], amount, f[5]);
        } else if (Expense.TYPE_CODE.equals(type)) {
            return new Expense(id, date, f[3], amount, f[5]);
        }
        throw new IllegalArgumentException("알 수 없는 유형: " + type);
    }

    /**
     * 전체 데이터를 저장한다.
     * 임시 파일에 먼저 쓴 뒤 교체하므로, 저장 도중 오류가 나도 기존 파일이 깨지지 않는다.
     */
    public void save(AccountBook book) throws IOException {
        Path dir = dataFile.toAbsolutePath().getParent();
        if (dir != null) {
            Files.createDirectories(dir);
        }
        Path temp = dataFile.resolveSibling(dataFile.getFileName() + ".tmp");
        try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
            writer.write(HEADER);
            writer.newLine();
            for (Transaction t : book.getAll()) {
                writer.write(t.toCsv());
                writer.newLine();
            }
        }
        Files.move(temp, dataFile, StandardCopyOption.REPLACE_EXISTING);
        Files.writeString(budgetFile, String.valueOf(book.getMonthlyBudget()), StandardCharsets.UTF_8);
    }
}
