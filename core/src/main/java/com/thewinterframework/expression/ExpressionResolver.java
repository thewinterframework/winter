package com.thewinterframework.expression;

import com.thewinterframework.expression.converter.Converter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Resolves annotation expressions to their corresponding values.
 */
public interface ExpressionResolver {

  /**
   * Resolves the given expression for the specified method and return type.
   *
   * @param expression         the expression to resolve
   * @param expectedReturnType the expected return type
   * @param <T>                the type of the resolved value
   * @return the resolved value, or null if the expression evaluates to null
   * @throws IllegalArgumentException if the expression is invalid or its result cannot be converted
   */
  @Nullable
  <T> T resolve(final String expression, final Class<T> expectedReturnType);

  /**
   * Resolves an expression that must produce a value.
   *
   * @param expression         the expression to resolve
   * @param expectedReturnType the expected return type
   * @param <T>                the type of the resolved value
   * @return the resolved value
   * @throws IllegalArgumentException if the expression cannot be resolved or evaluates to null
   */
  default <T> @NotNull T resolveRequired(final @NotNull String expression, final @NotNull Class<T> expectedReturnType) {
    final var value = resolve(expression, expectedReturnType);
    if (value == null) {
      throw new IllegalArgumentException(
          "Expression '" + expression + "' evaluated to null, expected " + expectedReturnType.getSimpleName());
    }
    return value;
  }

  /**
   * Adds a fixed value that expressions can read. Use {@link #addContextSupplier} for values that are replaced on
   * reload.
   *
   * @param key   The key of the context
   * @param value The value of the context
   */
  void addContext(final @NotNull String key, final @NotNull Object value);

  /**
   * Adds a value that is read again every time an expression uses it.
   *
   * @param key      The key of the context
   * @param supplier Supplies the current value
   */
  void addContextSupplier(final @NotNull String key, final @NotNull Supplier<?> supplier);

  <S, T> void addConverter(final Class<S> source, final Class<T> target, final Converter<S, T> converter);
}
