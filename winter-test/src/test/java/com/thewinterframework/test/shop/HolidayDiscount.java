package com.thewinterframework.test.shop;

import com.thewinterframework.component.annotation.Component;
import com.thewinterframework.wire.condition.common.expression.RequiresExpr;

@Component
@RequiresExpr("1 > 2")
public final class HolidayDiscount {}
