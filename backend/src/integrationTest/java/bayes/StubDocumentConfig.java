package bayes;

import bayes.domain.disclosure.port.DisclosureDocumentSource;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import static bayes.module.classifier.fixture.DisclosureDocumentFixture.원문;

// 분류가 실제 DART를 부르지 않게 녹화한 원문을 돌려준다
@TestConfiguration(proxyBeanMethods = false)
public class StubDocumentConfig {

    @Bean
    @Primary
    public StubDocuments stubDocuments() {
        return new StubDocuments();
    }

    public static class StubDocuments implements DisclosureDocumentSource {

        private final List<String> calls = new CopyOnWriteArrayList<>();
        private final List<Boolean> inTransaction = new CopyOnWriteArrayList<>();
        private volatile Function<String, String> answer;

        public StubDocuments() {
            초기화();
        }

        public void 초기화() {
            calls.clear();
            inTransaction.clear();
            answer = rceptNo -> 원문("rights-issue.xml");
        }

        public void 응답(Function<String, String> answer) {
            this.answer = answer;
        }

        public List<String> 호출된_접수번호() {
            return calls;
        }

        public List<Boolean> 호출_중_트랜잭션() {
            return inTransaction;
        }

        @Override
        public String fetch(String rceptNo) {
            calls.add(rceptNo);
            inTransaction.add(TransactionSynchronizationManager.isActualTransactionActive());
            return answer.apply(rceptNo);
        }
    }
}
