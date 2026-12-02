import java.nio.file.Path;

/**
 * 프로그램 시작점.
 * 실행 인자로 데이터 폴더를 지정할 수 있다. (기본값: data)
 *   java -cp out Main          → ./data 폴더 사용
 *   java -cp out Main mydata   → ./mydata 폴더 사용
 */
public class Main {
    public static void main(String[] args) {
        Path dataDir = Path.of(args.length > 0 ? args[0] : "data");
        new LedgerApp(dataDir).run();
    }
}
