package com.ledgerai.core.model

object DefaultCategories {
    val all = listOf(
        Category(1, "餐饮", TransactionType.EXPENSE, "🍽️", 0xFFE78FA1, 1, keywords = listOf("午餐", "晚餐", "早餐", "外卖", "奶茶", "咖啡", "火锅", "星巴克"), priority = 20),
        Category(2, "购物", TransactionType.EXPENSE, "🛍️", 0xFFD8A45F, 2, keywords = listOf("购物", "淘宝", "京东", "衣服", "鞋", "超市", "便利店", "买菜"), priority = 20),
        Category(3, "交通", TransactionType.EXPENSE, "🚗", 0xFF8DCDBB, 3, keywords = listOf("打车", "地铁", "公交", "出租", "停车", "加油", "高铁", "机票"), priority = 20),
        Category(4, "医疗", TransactionType.EXPENSE, "💊", 0xFF91A8D0, 4, keywords = listOf("医院", "药", "体检", "挂号", "牙", "医疗"), priority = 20),
        Category(5, "家庭", TransactionType.EXPENSE, "👨‍👩‍👧", 0xFFE0B36A, 5, keywords = listOf("爸爸", "妈妈", "父亲", "母亲", "爸", "妈", "爷爷", "奶奶", "外公", "外婆", "家里", "家用"), priority = 90),
        Category(6, "伴侣", TransactionType.EXPENSE, "💗", 0xFFE9A7B6, 6, keywords = listOf("女朋友", "女友", "对象", "宝贝", "老婆", "妻子", "媳妇"), priority = 85),
        Category(7, "居住", TransactionType.EXPENSE, "🏠", 0xFFC8B28A, 7, keywords = listOf("房租", "租金", "房贷", "住宿"), priority = 30),
        Category(8, "生活服务", TransactionType.EXPENSE, "🧾", 0xFFA8DCCF, 8, keywords = listOf("水电", "电费", "水费", "物业", "快递", "理发", "洗衣"), priority = 20),
        Category(9, "学习", TransactionType.EXPENSE, "📚", 0xFF7BA7D7, 9, keywords = listOf("书", "课程", "学习", "培训", "文具"), priority = 20),
        Category(10, "娱乐", TransactionType.EXPENSE, "🎮", 0xFFB9A7E8, 10, keywords = listOf("电影", "游戏", "演唱会", "娱乐", "会员", "音乐"), priority = 20),
        Category(11, "旅行", TransactionType.EXPENSE, "✈️", 0xFF7DBB8E, 11, keywords = listOf("酒店", "旅游", "旅行", "门票"), priority = 20),
        Category(12, "人情往来", TransactionType.EXPENSE, "🎁", 0xFFE08A7A, 12, keywords = listOf("红包", "礼物", "份子钱", "随礼"), priority = 10),
        Category(13, "其他", TransactionType.EXPENSE, "•••", 0xFFB8C2C8, 13),
        Category(14, "无分类", TransactionType.EXPENSE, uncategorizedIcon(), uncategorizedColor(TransactionType.EXPENSE), 14, priority = Int.MIN_VALUE),
        Category(101, "工资", TransactionType.INCOME, "💼", 0xFFD8A45F, 1, keywords = listOf("工资", "薪资", "薪水"), priority = 50),
        Category(102, "副业", TransactionType.INCOME, "💻", 0xFF8DCDBB, 2, keywords = listOf("副业", "兼职"), priority = 40),
        Category(103, "理财收入", TransactionType.INCOME, "📈", 0xFF91A8D0, 3, keywords = listOf("理财", "分红", "利息"), priority = 40),
        Category(104, "报销", TransactionType.INCOME, "🧾", 0xFFB9A7E8, 4, keywords = listOf("报销", "退款"), priority = 40),
        Category(105, "其他收入", TransactionType.INCOME, "💰", 0xFFB8C2C8, 5),
        Category(106, "无分类", TransactionType.INCOME, uncategorizedIcon(), uncategorizedColor(TransactionType.INCOME), 6, priority = Int.MIN_VALUE),
    )

    fun fallback(type: TransactionType): Category =
        all.first { it.type == type && (it.name == "其他" || it.name == "其他收入") }
}
