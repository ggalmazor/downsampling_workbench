package com.ggalmazor.workbench;

/** A downsampling algorithm configuration: one of LTTB, RDP, or PIP. */
public sealed interface Reduction permits Reduction.Lttb, Reduction.Rdp, Reduction.Pip {

  /** Largest Triangle Three Buckets. */
  record Lttb(int buckets) implements Reduction {
    public Lttb { if (buckets < 2) throw new IllegalArgumentException("buckets must be >= 2, got " + buckets); }
  }

  /** Ramer-Douglas-Peucker. */
  record Rdp(double epsilon) implements Reduction {
    public Rdp { if (epsilon < 0) throw new IllegalArgumentException("epsilon must be >= 0, got " + epsilon); }
  }

  /** Perceptually Important Points. */
  record Pip(int targetSize) implements Reduction {
    public Pip { if (targetSize < 2) throw new IllegalArgumentException("targetSize must be >= 2, got " + targetSize); }
  }

  static Reduction lttb(int buckets)    { return new Lttb(buckets); }
  static Reduction rdp(double epsilon)  { return new Rdp(epsilon); }
  static Reduction pip(int targetSize)  { return new Pip(targetSize); }

  /** Parses an algorithm name and numeric parameter into a Reduction. */
  static Reduction from(String algorithm, double param) {
    return switch (algorithm) {
      case "rdp" -> rdp(param);
      case "pip" -> pip((int) param);
      default    -> lttb((int) param);
    };
  }
}
