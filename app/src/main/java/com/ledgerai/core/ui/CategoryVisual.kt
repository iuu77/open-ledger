package com.ledgerai.core.ui

import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocalDining
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.ledgerai.core.designsystem.Apricot
import com.ledgerai.core.designsystem.Blush
import com.ledgerai.core.designsystem.Mint
import com.ledgerai.core.designsystem.MintLight

data class CategoryVisual(
    val icon: ImageVector,
    val tint: Color,
    val container: Color,
)

fun categoryVisual(categoryName: String): CategoryVisual =
    when (categoryName) {
        "餐饮" -> CategoryVisual(Icons.Outlined.LocalDining, Color(0xFFD45D75), Color(0xFFFFE4EA))
        "购物" -> CategoryVisual(Icons.Outlined.ShoppingBag, Color(0xFFB27222), Color(0xFFFFE9CC))
        "交通" -> CategoryVisual(Icons.Outlined.DirectionsCar, Color(0xFF31806F), Color(0xFFDFF3EC))
        "医疗" -> CategoryVisual(Icons.Outlined.LocalHospital, Color(0xFF5D75B8), Color(0xFFE4EBFF))
        "娱乐" -> CategoryVisual(Icons.Outlined.SportsEsports, Color(0xFF7D61BE), Color(0xFFF0E9FF))
        "生活服务" -> CategoryVisual(Icons.AutoMirrored.Outlined.ReceiptLong, Color(0xFF438274), Color(0xFFE2F5EF))
        "家庭" -> CategoryVisual(Icons.Outlined.Groups, Color(0xFF9A6A16), Color(0xFFFFE9C2))
        "伴侣", "女朋友" -> CategoryVisual(Icons.Outlined.FavoriteBorder, Blush, Color(0xFFFFE5EC))
        "居住" -> CategoryVisual(Icons.Outlined.Apartment, Color(0xFF8A6B35), Color(0xFFF3E8D1))
        "学习" -> CategoryVisual(Icons.Outlined.School, Color(0xFF3F77B3), Color(0xFFE3F0FF))
        "旅行" -> CategoryVisual(Icons.Outlined.FlightTakeoff, Color(0xFF4C8A57), Color(0xFFE5F4E8))
        "红包", "人情往来" -> CategoryVisual(Icons.Outlined.CardGiftcard, Color(0xFFC95646), Color(0xFFFFE4DF))
        "工资" -> CategoryVisual(Icons.Outlined.WorkOutline, Apricot, Color(0xFFFFE9CC))
        "副业" -> CategoryVisual(Icons.Outlined.Payments, Mint, MintLight)
        "理财收入" -> CategoryVisual(Icons.Outlined.Savings, Color(0xFF5D75B8), Color(0xFFE4EBFF))
        "报销" -> CategoryVisual(Icons.AutoMirrored.Outlined.ReceiptLong, Color(0xFF7D61BE), Color(0xFFF0E9FF))
        "其他收入" -> CategoryVisual(Icons.Outlined.AttachMoney, Mint, MintLight)
        else -> CategoryVisual(Icons.Outlined.MoreHoriz, Color(0xFF7C8A86), Color(0xFFEAF3EF))
    }
