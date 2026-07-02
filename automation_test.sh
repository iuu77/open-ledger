#!/bin/bash

# LedgerAI 自动化测试脚本
# 测试所有已实现的功能

echo "🚀 开始 LedgerAI 自动化测试..."

# 1. 启动应用并等待主界面加载
echo "📱 启动应用..."
adb shell am force-stop com.ledgerai
adb shell am start -n com.ledgerai/.MainActivity
echo "⏳ 等待应用启动..."
sleep 5

# 2. 截取初始界面
echo "📸 截取初始界面..."
adb shell screencap -p /sdcard/screenshot_01_initial.png
adb pull /sdcard/screenshot_01_initial.png
echo "✅ 应用已启动"

# 3. 测试聊天功能
echo ""
echo "💬 测试聊天功能..."
# 点击聊天按钮
adb shell input tap 500 1000
sleep 2
# 截图
adb shell screencap -p /sdcard/screenshot_02_chat.png
adb pull /sdcard/screenshot_02_chat.png
echo "✅ 聊天界面已打开"

# 4. 测试滑动功能
echo "🔄 测试聊天界面滑动..."
adb shell input swipe 500 800 500 200 300
sleep 1
# 再次滑动
adb shell input swipe 500 800 500 200 300
sleep 1
# 截图
adb shell screencap -p /sdcard/screenshot_03_chat_scroll.png
adb pull /sdcard/screenshot_03_chat_scroll.png
echo "✅ 聊天滑动测试完成"

# 5. 返回主界面
echo "🏠 返回主界面..."
adb shell input keyevent KEYCODE_BACK
sleep 2

# 6. 测试统计页面
echo "📊 测试统计页面..."
adb shell input tap 500 500
sleep 3
# 截图
adb shell screencap -p /sdcard/screenshot_04_stats.png
adb pull /sdcard/screenshot_04_stats.png
echo "✅ 统计界面已打开"

# 7. 测试月份切换（避免闪退）
echo "📅 测试月份切换..."
for i in {1..3}; do
    adb shell input swipe 100 800 100 200 200
    sleep 1
done
# 截图
adb shell screencap -p /sdcard/screenshot_05_month_switch.png
adb pull /sdcard/screenshot_05_month_switch.png
echo "✅ 月份切换测试完成"

# 8. 返回主界面
echo "🏠 返回主界面..."
adb shell input keyevent KEYCODE_BACK
sleep 2

# 9. 测试账单列表
echo "📋 测试账单列表..."
# 滑动查看账单
adb shell input swipe 500 700 500 300 300
sleep 1
# 滑动到账单卡片
adb shell input swipe 500 700 500 300 300
sleep 1
# 截图
adb shell screencap -p /sdcard/screenshot_06_bill_list.png
adb pull /sdcard/screenshot_06_bill_list.png
echo "✅ 账单列表测试完成"

# 10. 测试账单卡片滑动操作
echo "🎯 测试账单卡片滑动操作..."
# 向左滑动卡片查看操作
adb shell input swipe 300 600 700 600 200
sleep 1
# 向右滑动卡片查看操作
adb shell input swipe 700 600 300 600 200
sleep 1
# 截图
adb shell screencap -p /sdcard/screenshot_07_card_swipe.png
adb pull /sdcard/screenshot_07_card_swipe.png
echo "✅ 账单卡片滑动测试完成"

# 11. 返回主界面
echo "🏠 返回主界面..."
adb shell input keyevent KEYCODE_BACK
sleep 2

# 12. 测试日历功能
echo "📅 测试日历功能..."
adb shell input tap 300 800
sleep 3
# 截图
adb shell screencap -p /sdcard/screenshot_08_calendar.png
adb pull /sdcard/screenshot_08_calendar.png
echo "✅ 日历界面已打开"

# 13. 测试月份切换
echo "🔄 测试日历月份切换..."
adb shell input swipe 500 700 500 300 200
sleep 1
# 截图
adb shell screencap -p /sdcard/screenshot_09_calendar_month.png
adb pull /sdcard/screenshot_09_calendar_month.png
echo "✅ 日历月份切换测试完成"

# 14. 返回主界面
echo "🏠 返回主界面..."
adb shell input keyevent KEYCODE_BACK
sleep 2

# 15. 测试分类功能
echo "🏷️ 测试分类显示..."
# 打开添加账单界面
adb shell input tap 500 1200
sleep 3
# 截图查看分类排序
adb shell screencap -p /sdcard/screenshot_10_categories.png
adb pull /sdcard/screenshot_10_categories.png
echo "✅ 分类显示测试完成"

echo ""
echo "🎉 所有功能测试完成！"
echo ""
echo "📁 测试截图已保存到当前目录："
ls -la screenshot_*.png
echo ""
echo "📊 可以查看这些截图来验证功能是否正常工作"