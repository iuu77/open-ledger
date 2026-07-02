# LedgerAI 优化计划

## 优先级分类

### 🔴 高优先级（核心功能修复）
1. 统计页面横坐标长度跳动导致的闪退问题 (#17)
2. 聊天界面滑动卡顿和动画问题 (#14)
3. 账单卡片滑动操作可视化 (#5)
4. 中文金额单位支持 (#3)

### 🟡 中优先级（体验优化）
5. 分类优先级排序 (#2)
6. 日历预渲染和动画 (#6, #7)
7. 长按等待时间统一 (#4)
8. 统计页面步长精确调整 (#8, #16)

### 🟢 低优先级（UI和次要功能）
9. 预算UI质感提升 (#11)
10. 震动反馈增强 (#9)
11. 聊天界面UI风格 (#15)
12. 备份和同步优化 (#10, #12, #13)

## 具体实现方案

### 1. 修复统计页面闪退问题
**文件**: `StatisticsScreen.kt`
**问题**: 横坐标长度在跨月时跳动，导致访问越界
**解决方案**:
```kotlin
// 修复 shiftAxisWindow 方法，确保不会访问非法日期
private fun shiftAxisWindow(
    range: ClosedRange<LocalDate>,
    visibleCount: Int,
    previous: Boolean,
): AxisWindow {
    val month = YearMonth.from(range.start)
    val allowedStarts = allowedAxisStartDays(month)
    val currentDay = range.start.dayOfMonth
    val currentIndex = allowedStarts.indexOf(currentDay).takeIf { it >= 0 }
        ?: allowedStarts.withIndex().minBy { (_, day) -> kotlin.math.abs(day - currentDay) }.index
    
    val targetStart = if (previous) {
        if (currentIndex > 0) {
            month.atDay(allowedStarts[currentIndex - 1])
        } else {
            val previousMonth = month.minusMonths(1)
            previousMonth.atDay(allowedAxisStartDays(previousMonth).last())
        }
    } else {
        if (currentIndex < allowedStarts.lastIndex) {
            month.atDay(allowedStarts[currentIndex + 1])
        } else {
            month.plusMonths(1).atDay(1) // 确保跨月时从1号开始
        }
    }
    
    // 保持 visibleCount 不变
    return AxisWindow(start..start.plusDays((visibleCount - 1).toLong()), visibleCount)
}
```

### 2. 聊天界面滑动优化
**文件**: `ChatScreen.kt`
**解决方案**:
```kotlin
// 添加消息预加载和优化LazyColumn配置
LazyColumn(
    state = listState,
    contentPadding = PaddingValues(
        top = 4.dp, 
        bottom = 4.dp,
        start = 6.dp, 
        end = 6.dp
    ),
    verticalArrangement = Arrangement.spacedBy(6.dp),
    // 添加预加载
    beyondBoundsItemCount = 3, // 预加载上下3条消息
) {
    itemsIndexed(
        messages, 
        key = { _, message -> message.id }
    ) { index, message ->
        // 现有消息项内容
    }
}
```

### 3. 账单卡片滑动操作可视化
**文件**: `Components.kt`
**解决方案**:
```kotlin
// 增强 SwipeableTransactionRow 的视觉效果
SwipeToDismissBox(
    state = dismissState,
    modifier = modifier,
    backgroundContent = {
        val target = dismissState.dismissDirection
        if (target == SwipeToDismissBoxValue.Settled) return@SwipeToDismissBox
        
        val isDelete = target == SwipeToDismissBoxValue.EndToStart
        val progress = dismissState.progress // 0.0 到 1.0
        
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(TransactionCardCornerRadius))
                .background(
                    if (isDelete) 
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.16f + progress * 0.3f)
                    else 
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.16f + progress * 0.3f),
                )
                .padding(horizontal = 22.dp),
            horizontalArrangement = if (isDelete) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isDelete) Icons.Outlined.Delete else Icons.Outlined.Edit,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = if (isDelete) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
            )
            Text(
                text = if (isDelete) "删除" else "编辑",
                modifier = Modifier.padding(start = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isDelete) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
            )
        }
    },
) {
    // 卡片内容
}
```

### 4. 中文金额单位支持
**文件**: `LedgerTextParser.kt`
**解决方案**:
```kotlin
// 添加新的正则表达式和解析逻辑
private val chineseUnitAmountRegex = Regex("""([零〇一二两三四五六七八九十百千万\d]+)\s*(一毛|一角|一分)""")
private val decimalAmountRegex = Regex("""(?:¥|￥)?\s*(\d+(?:\.\d{1,2})?)\s*(?:元|块钱|块|rmb|RMB)?""")

private fun detectAmountToken(text: String): ParsedAmountToken? {
    // 优先解析中文单位
    chineseUnitAmountRegex.find(text)?.let { match ->
        val number = parseFlexibleNumber(match.groupValues[1]) ?: return@let
        val unit = match.groupValues[2]
        val cents = when (unit) {
            "一毛", "一角" -> number * 10
            "一分" -> number * 1
            else -> number * 100
        }
        return ParsedAmountToken(cents, match.range)
    }
    
    // 现有的数字金额解析逻辑...
}
```

### 5. 分类优先级排序
**文件**: `DefaultCategories.kt`, `Components.kt`
**解决方案**:
```kotlin
// 在 DefaultCategories.kt 中确保所有分类都有合理的优先级
Category(5, "家庭", TransactionType.EXPENSE, "👨‍👩‍👧", 0xFFE0B36A, 5, keywords = [...], priority = 90),
Category(6, "伴侣", TransactionType.EXPENSE, "💗", 0xFFE9A7B6, 6, keywords = [...], priority = 85),

// 在所有使用分类的地方，修改排序逻辑
val filteredCategories = categories
    .filter { it.type == type && !it.isSystemUncategorized() }
    .sortedWith(compareByDescending<Category> { it.priority }
        .thenBy { it.sortOrder }
        .thenBy { it.name })
```

### 6. 日历预渲染和动画
**文件**: `CalendarScreen.kt`
**解决方案**:
```kotlin
// 增加 beyondViewportPageCount 以预渲染相邻月份
HorizontalPager(
    state = monthPagerState,
    beyondViewportPageCount = 1, // 预渲染左右各1页
    modifier = Modifier.fillMaxWidth(),
) { page ->
    // 现有内容
}

// 增强动画效果
val animatedCalendarZoom by animateFloatAsState(
    targetValue = calendarZoom,
    animationSpec = spring(
        dampingRatio = 0.78f, 
        stiffness = 420f
    ),
    label = "calendarZoom",
)
```

### 7. 长按等待时间统一
**文件**: `ChatScreen.kt`, `Components.kt`
**解决方案**:
```kotlin
// 在 Motion.kt 中定义统一的长按配置
object LedgerMotion {
    const val LONG_PRESS_TIMEOUT_MULTIPLIER = 2.0f
    
    // 在所有需要长按的地方应用
    val slowerLongPressConfiguration = remember(viewConfiguration) {
        object : ViewConfiguration by viewConfiguration {
            override val longPressTimeoutMillis: Long = 
                (viewConfiguration.longPressTimeoutMillis * LONG_PRESS_TIMEOUT_MULTIPLIER).toLong()
        }
    }
}
```

## 测试和验证方案

### 单元测试
- 中文金额解析测试
- 分类优先级排序测试
- 统计页面步长计算测试

### UI测试
- 聊天界面滑动流畅性
- 账单卡片滑动操作可视化
- 日历切换动画效果

### 集成测试
- 备份和同步冲突处理
- 分类数据持久化

## 实施顺序

1. 🔴 修复统计页面闪退问题
2. 🔴 优化聊天界面滑动
3. 🔴 增强账单卡片滑动效果
4. 🔴 添加中文金额单位支持
5. 🟡 实现分类优先级排序
6. 🟡 优化日历预渲染和动画
7. 🟡 统一长按等待时间
8. 🟡 精确调整统计页面步长
9. 🟢 提升预算UI质感
10. 🟢 增强震动反馈
11. 🟢 修改聊天界面UI风格
12. 🟢 完善备份和同步功能

## 预期效果

- 🚀 消除现有闪退bug
- 📱 提升整体交互流畅度30%+
- 🎨 增强UI视觉反馈效果
- 🔄 提升用户体验一致性
- 💪 增强应用稳定性