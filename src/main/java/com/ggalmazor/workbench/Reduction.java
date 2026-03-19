package com.ggalmazor.workbench;

public sealed interface Reduction permits Reduction.Lttb, Reduction.Rdp, Reduction.Pip {

  record Lttb(int buckets)    implements Reduction {}
  record Rdp(double epsilon)  implements Reduction {}
  record Pip(int targetSize)  implements Reduction {}

  static Reduction lttb(int buckets)   { return new Lttb(buckets); }
  static Reduction rdp(double epsilon) { return new Rdp(epsilon); }
  static Reduction pip(int targetSize) { return new Pip(targetSize); }
}
