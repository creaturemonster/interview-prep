package com.amigoscode.ds;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class DinnerPlatesTest {
    @Test void leetCodeExample(){DinnerPlates p=new DinnerPlates(2);for(int v=1;v<=5;v++)p.push(v);assertThat(p.popAtStack(0)).hasValue(2);p.push(20);p.push(21);assertThat(p.popAtStack(0)).hasValue(20);assertThat(p.popAtStack(2)).hasValue(21);assertThat(p.pop()).hasValue(5);assertThat(p.pop()).hasValue(4);assertThat(p.pop()).hasValue(3);assertThat(p.pop()).hasValue(1);assertThat(p.pop()).isEmpty();}
    @Test void rejectsZero(){assertThatThrownBy(()->new DinnerPlates(0)).isInstanceOf(IllegalArgumentException.class);}
    @Test void gapsFillLeftmostFirst(){DinnerPlates p=new DinnerPlates(1);for(int v=0;v<5;v++)p.push(v);p.popAtStack(3);p.popAtStack(1);p.push(100);p.push(200);p.push(300);assertThat(p.popAtStack(1)).hasValue(100);assertThat(p.popAtStack(3)).hasValue(200);assertThat(p.popAtStack(5)).hasValue(300);}
    @Test void popAtStackOutOfRange(){DinnerPlates p=new DinnerPlates(2);assertThat(p.popAtStack(-1)).isEmpty();assertThat(p.popAtStack(99)).isEmpty();assertThat(p.pop()).isEmpty();}
    @Test void popSkipsEmptiedRight(){DinnerPlates p=new DinnerPlates(1);p.push(1);p.push(2);p.push(3);p.popAtStack(2);p.popAtStack(1);assertThat(p.stackCount()).isEqualTo(1);assertThat(p.pop()).hasValue(1);}
}
