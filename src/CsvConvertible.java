/**
 * CSV 파일 한 줄로 변환할 수 있는 객체를 나타내는 인터페이스.
 * 파일 저장 시 FileManager가 이 인터페이스를 통해 객체를 문자열로 바꾼다.
 */
public interface CsvConvertible {
    /** 객체를 CSV 한 줄(줄바꿈 제외)로 변환한다. */
    String toCsv();
}
