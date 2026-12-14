package com.amigoscode.ds;
import org.junit.jupiter.api.Test;
import static com.amigoscode.ds.Multiplier.multiply;
import static org.assertj.core.api.Assertions.*;
class MultiplierTest {
    @Test void projectIsWiredUp(){assertThat(Multiplier.class).isNotNull();}
    @Test void multipliesTwoPositiveNumbers(){assertThat(multiply(6,7)).isEqualTo(42);}
    @Test void signsAndZero(){assertThat(multiply(-6,7)).isEqualTo(-42);assertThat(multiply(6,-7)).isEqualTo(-42);assertThat(multiply(-6,-7)).isEqualTo(42);assertThat(multiply(0,123)).isZero();assertThat(multiply(-123,0)).isZero();}
    @Test void boundaries(){assertThat(multiply(Integer.MIN_VALUE,1)).isEqualTo(Integer.MIN_VALUE);assertThat(multiply(-65536,32768)).isEqualTo(Integer.MIN_VALUE);assertThat(multiply(Integer.MAX_VALUE,1)).isEqualTo(Integer.MAX_VALUE);}
    @Test void overflow(){assertThatThrownBy(()->multiply(Integer.MAX_VALUE,2)).isInstanceOf(ArithmeticException.class).hasMessageContaining("overflow");assertThatThrownBy(()->multiply(Integer.MIN_VALUE,-1)).isInstanceOf(ArithmeticException.class);}
}
