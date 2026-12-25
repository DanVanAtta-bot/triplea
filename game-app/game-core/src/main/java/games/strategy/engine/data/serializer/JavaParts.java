package games.strategy.engine.data.serializer;

/** Whether the reader of a text save accepts the parts that are Java-encoded. */
public enum JavaParts {
  ACCEPTED,
  REFUSED;

  /**
   * Must be called before decoding any Java-encoded part.
   *
   * @throws IllegalStateException if such parts are refused.
   */
  public void requireAccepted() {
    if (this == REFUSED) {
      throw new IllegalStateException("Save has Java-encoded parts, which are refused here");
    }
  }
}
