package com.ggalmazor.workbench;

import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReductionTest {

  // region from factory

  @Test
  void from_lttb_returns_lttb_with_given_buckets() {
    assertThat(Reduction.from("lttb", 50), is(new Reduction.Lttb(50)));
  }

  @Test
  void from_rdp_returns_rdp_with_given_epsilon() {
    assertThat(Reduction.from("rdp", 0.5), is(new Reduction.Rdp(0.5)));
  }

  @Test
  void from_pip_returns_pip_with_given_target_size() {
    assertThat(Reduction.from("pip", 40), is(new Reduction.Pip(40)));
  }

  @Test
  void from_unknown_algorithm_defaults_to_lttb() {
    assertThat(Reduction.from("unknown", 30), is(new Reduction.Lttb(30)));
  }

  // endregion

  // region input validation

  @Test
  void lttb_rejects_buckets_below_two() {
    assertThrows(IllegalArgumentException.class, () -> new Reduction.Lttb(1));
  }

  @Test
  void lttb_accepts_buckets_equal_to_two() {
    assertThat(new Reduction.Lttb(2).buckets(), is(2));
  }

  @Test
  void rdp_rejects_negative_epsilon() {
    assertThrows(IllegalArgumentException.class, () -> new Reduction.Rdp(-0.1));
  }

  @Test
  void rdp_accepts_zero_epsilon() {
    assertThat(new Reduction.Rdp(0.0).epsilon(), is(0.0));
  }

  @Test
  void pip_rejects_target_size_below_two() {
    assertThrows(IllegalArgumentException.class, () -> new Reduction.Pip(1));
  }

  @Test
  void pip_accepts_target_size_equal_to_two() {
    assertThat(new Reduction.Pip(2).targetSize(), is(2));
  }

  // endregion
}
