/** 존재하지 않는 번호의 내역을 찾으려 할 때 발생하는 예외 */
public class TransactionNotFoundException extends Exception {
    private static final long serialVersionUID = 1L;

    public TransactionNotFoundException(int id) {
        super(id + "번 내역이 존재하지 않습니다.");
    }
}
