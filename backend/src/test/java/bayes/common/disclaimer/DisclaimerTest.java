package bayes.common.disclaimer;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;

import static org.assertj.core.api.Assertions.assertThat;

class DisclaimerTest {

    @Test
    @Tag("REQ-DIS-01")
    void SHORT는_추적표의_면책_문구와_같다() {
        // when & then
        assertThat(Disclaimer.SHORT).isEqualTo("※ 과거 통계와 공시 사실이며 투자 권유가 아닙니다. 투자 판단과 책임은 본인에게 있습니다.");
    }

    @Test
    @Tag("REQ-DIS-03")
    void STAT_NOTICE는_추적표의_통계_고지_문구와_같다() {
        // when & then
        assertThat(Disclaimer.STAT_NOTICE).isEqualTo("과거 결과는 미래 수익을 보장하지 않습니다");
    }

    @Test
    @Tag("REQ-DIS-04")
    void 상수_전용_클래스라_상속도_생성도_할_수_없다() {
        // when
        Constructor<?>[] constructors = Disclaimer.class.getDeclaredConstructors();

        // then
        assertThat(Modifier.isFinal(Disclaimer.class.getModifiers())).isTrue();
        assertThat(constructors).allMatch(c -> Modifier.isPrivate(c.getModifiers()));
    }
}
