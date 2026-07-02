"""
将记账 Excel 文件转换为 LedgerAI 备份 JSON 格式。
使用方法: python excel_to_backup.py <输出路径>
"""

import json
import sys
import os
from datetime import datetime, timezone
from openpyxl import load_workbook

# 支出分类 -> categoryId 映射（与 app 中 DefaultCategories 一致）
EXPENSE_CATEGORIES = {
    "餐饮": {"id": 1, "icon": "🍽️", "color": 0xFFE8B4B4},
    "吃饭": {"id": 1, "icon": "🍽️", "color": 0xFFE8B4B4},
    "购物": {"id": 2, "icon": "🛍️", "color": 0xFFB8D4E3},
    "交通": {"id": 3, "icon": "🚗", "color": 0xFFB8D4E3},
    "医疗": {"id": 4, "icon": "🏥", "color": 0xFFD4B8E3},
    "家庭": {"id": 5, "icon": "🏠", "color": 0xFFB8E3D4},
    "伴侣": {"id": 6, "icon": "💑", "color": 0xFFE3B8D4},
    "居住": {"id": 7, "icon": "🏡", "color": 0xFFE3D4B8},
    "住房": {"id": 7, "icon": "🏡", "color": 0xFFE3D4B8},
    "生活服务": {"id": 8, "icon": "🔧", "color": 0xFFB8E3E3},
    "学习": {"id": 9, "icon": "📚", "color": 0xFFE3E3B8},
    "娱乐": {"id": 10, "icon": "🎮", "color": 0xFFB8B8E3},
    "旅行": {"id": 11, "icon": "✈️", "color": 0xFFE3B8B8},
    "人情往来": {"id": 12, "icon": "🎁", "color": 0xFFD4E3B8},
    "外表": {"id": 13, "icon": "💄", "color": 0xFFE3B8D4},
    "衣服": {"id": 13, "icon": "👔", "color": 0xFFE3B8D4},
    "工作": {"id": 14, "icon": "💼", "color": 0xFFC8E3C8},
    "其他": {"id": 15, "icon": "📌", "color": 0xFFD4D4D4},
    "无分类": {"id": 0, "icon": "📌", "color": 0xFFD4D4D4},
}

# 收入分类
INCOME_CATEGORIES = {
    "工资": {"id": 100, "icon": "💰", "color": 0xFFB8E3C8},
    "副业": {"id": 101, "icon": "💻", "color": 0xFFB8E3C8},
    "理财收入": {"id": 102, "icon": "📈", "color": 0xFFB8E3C8},
    "报销": {"id": 103, "icon": "📋", "color": 0xFFB8E3C8},
    "住房公积金": {"id": 104, "icon": "🏦", "color": 0xFFB8E3C8},
    "收入1": {"id": 105, "icon": "📥", "color": 0xFFB8E3C8},
    "收入2": {"id": 106, "icon": "📥", "color": 0xFFB8E3C8},
    "其他收入": {"id": 107, "icon": "📥", "color": 0xFFB8E3C8},
}


def parse_excel(filepath):
    """解析 Excel 文件，返回 (transactions, income_transactions)"""
    wb = load_workbook(filepath, data_only=True)
    all_expenses = []
    all_incomes = []

    # 从文件名判断年份
    filename = os.path.basename(filepath)
    import re
    year_match = re.search(r'(\d{4})', filename)
    year = int(year_match.group(1)) if year_match else 2025

    for sheet_name in wb.sheetnames:
        ws = wb[sheet_name]
        if sheet_name == "图表数据" or "模板" in sheet_name:
            continue

        month_num = parse_month_from_sheet(sheet_name)
        if month_num is None:
            continue

        expenses, incomes = parse_sheet(ws, year, month_num)
        all_expenses.extend(expenses)
        all_incomes.extend(incomes)

    return all_expenses, all_incomes


def parse_month_from_sheet(sheet_name):
    """从 sheet 名称解析月份数字"""
    name = sheet_name.strip()
    month_map = {
        "1月": 1, "2月": 2, "3月": 3, "4月": 4, "5月": 5, "6月": 6,
        "7月": 7, "8月": 8, "9月": 9, "10月": 10, "11月": 11, "12月": 12,
        "01月": 1, "02月": 2, "03月": 3, "04月": 4, "05月": 5, "06月": 6,
        "07月": 7, "08月": 8, "09月": 9,
    }
    
    for key, val in month_map.items():
        if key in name:
            return val
    return None


def normalize_category_name(name, is_income=False):
    """将 Excel 中的分类名标准化为 app 中的分类名"""
    if name is None or str(name).strip() == "":
        return "无分类" if not is_income else "其他收入"

    name = str(name).strip()
    
    if is_income:
        if name in INCOME_CATEGORIES:
            return name
        return "其他收入"

    # 支出：直接映射
    if name in EXPENSE_CATEGORIES:
        return name
    # 模糊匹配
    for key in EXPENSE_CATEGORIES:
        if key in name or name in key:
            return key
    return "其他"


def parse_sheet(ws, year, month_num):
    """解析单个 sheet 的内容"""
    expenses = []
    incomes = []
    
    # 先找收入数据（B列=项目名, C列=金额）
    income_start = None
    for r in range(1, min(ws.max_row + 1, 50)):
        b = str(ws.cell(r, 2).value or "").strip()
        c = str(ws.cell(r, 3).value or "").strip()
        if b == "项目" and c == "金额":
            income_start = r + 1
            break
    
    if income_start:
        for r in range(income_start, ws.max_row + 1):
            b_val = ws.cell(r, 2).value
            c_val = ws.cell(r, 3).value
            if b_val is None or c_val is None:
                continue
            category_name = str(b_val).strip()
            try:
                amount = float(c_val)
            except (ValueError, TypeError):
                continue
            if amount <= 0:
                continue
            # 跳过 "总支出"、"总存款" 等汇总行
            if "总" in category_name or "存款" in category_name:
                continue
            incomes.append({
                "category": normalize_category_name(category_name, is_income=True),
                "amount": amount,
                "note": category_name,
                "year": year,
                "month": month_num,
            })

    # 找支出数据
    # 数据在列 E(5)=项目, F(6)=日期, G(7)=金额, H(8)=备注
    expense_start = None
    for r in range(1, min(ws.max_row + 1, 50)):
        e = str(ws.cell(r, 5).value or "").strip()
        f = str(ws.cell(r, 6).value or "").strip()
        g = str(ws.cell(r, 7).value or "").strip()
        if e == "项目" and "日期" in f and "支出" in g:
            expense_start = r + 1
            break
    
    if expense_start:
        for r in range(expense_start, ws.max_row + 1):
            e_val = ws.cell(r, 5).value  # 分类
            f_val = ws.cell(r, 6).value  # 日期
            g_val = ws.cell(r, 7).value  # 金额
            h_val = ws.cell(r, 8).value  # 备注

            if e_val is None or f_val is None or g_val is None:
                continue

            category_name = str(e_val).strip()
            if category_name in ("", "项目"):
                continue
            if "总支出" in category_name:
                continue

            try:
                amount = float(g_val)
            except (ValueError, TypeError):
                continue
            if amount <= 0:
                continue

            # 解析日期
            if hasattr(f_val, "strftime"):
                date_obj = f_val
            else:
                # Try to parse as date string
                try:
                    from datetime import datetime as dt
                    date_obj = dt.strptime(str(f_val).strip(), "%Y-%m-%d")
                except (ValueError, TypeError):
                    continue

            note = str(h_val).strip() if h_val else category_name

            expenses.append({
                "category": normalize_category_name(category_name, is_income=False),
                "amount": amount,
                "note": note,
                "date": date_obj,
            })

    return expenses, incomes


def build_backup_json(all_expenses, all_incomes):
    """构建 LedgerAI 备份 JSON"""
    transactions = []
    categories_set = {}
    
    tx_id = 1
    
    # 收入交易
    for inc in all_incomes:
        cat_info = INCOME_CATEGORIES.get(inc["category"], INCOME_CATEGORIES["其他收入"])
        cat_id = cat_info["id"]
        if cat_id not in categories_set:
            categories_set[cat_id] = {
                "name": inc["category"],
                "type": "INCOME",
                "icon": cat_info["icon"],
                "color": cat_info["color"],
                "sortOrder": cat_id,
                "isDefault": False,
                "keywords": [],
                "priority": 5,
            }
        
        # 收入用该月15号作为默认日期
        y = inc.get("year", 2025)
        m = inc.get("month", 1)
        occurred_at = int(datetime(y, m, 15, 12, 0, tzinfo=timezone.utc).timestamp() * 1000)
        
        amount_cents = int(round(inc["amount"] * 100))
        
        transactions.append({
            "id": tx_id,
            "type": "INCOME",
            "amountCents": amount_cents,
            "categoryId": cat_id,
            "categoryName": inc["category"],
            "categoryIcon": cat_info["icon"],
            "categoryColor": cat_info["color"],
            "note": inc["note"],
            "merchant": None,
            "occurredAtMillis": occurred_at,
            "createdAtMillis": occurred_at,
            "updatedAtMillis": occurred_at,
            "isPinned": False,
        })
        tx_id += 1
    
    # 支出交易
    for exp in all_expenses:
        cat_info = EXPENSE_CATEGORIES.get(exp["category"], EXPENSE_CATEGORIES["其他"])
        cat_id = cat_info["id"]
        if cat_id not in categories_set:
            categories_set[cat_id] = {
                "name": exp["category"],
                "type": "EXPENSE",
                "icon": cat_info["icon"],
                "color": cat_info["color"],
                "sortOrder": cat_id,
                "isDefault": cat_id <= 15,
                "keywords": [],
                "priority": 5,
            }
        
        date_obj = exp["date"]
        occurred_at = int(datetime(
            date_obj.year, date_obj.month, date_obj.day,
            12, 0, 0, tzinfo=timezone.utc
        ).timestamp() * 1000)
        amount_cents = int(round(exp["amount"] * 100))
        
        transactions.append({
            "id": tx_id,
            "type": "EXPENSE",
            "amountCents": amount_cents,
            "categoryId": cat_id,
            "categoryName": exp["category"],
            "categoryIcon": cat_info["icon"],
            "categoryColor": cat_info["color"],
            "note": exp["note"],
            "merchant": None,
            "occurredAtMillis": occurred_at,
            "createdAtMillis": occurred_at,
            "updatedAtMillis": occurred_at,
            "isPinned": False,
        })
        tx_id += 1
    
    # 构建分类列表
    categories = []
    for cat_id, cat_info in categories_set.items():
        categories.append({
            "id": cat_id,
            "name": cat_info["name"],
            "type": cat_info["type"],
            "icon": cat_info["icon"],
            "color": cat_info["color"],
            "sortOrder": cat_info["sortOrder"],
            "isDefault": cat_info["isDefault"],
            "keywords": cat_info["keywords"],
            "priority": cat_info["priority"],
        })
    
    # 构建完整备份
    backup = {
        "schemaVersion": 1,
        "backupVersion": 1,
        "app": "LedgerAI",
        "appVersion": "2.0.0",
        "exportedAtMillis": int(datetime.now(timezone.utc).timestamp() * 1000),
        "createdAt": int(datetime.now(timezone.utc).timestamp() * 1000),
        "includedSections": ["Categories", "Budget", "Transactions", "Chat"],
        "budget": {
            "monthlyBudgetCents": 500000
        },
        "categories": categories,
        "transactions": transactions,
        "chatMessages": []
    }
    
    return backup


def main():
    # 文件路径
    files = [
        "/Users/ts/Library/CloudStorage/OneDrive-个人/文档/记账-2025.xlsx",
        "/Users/ts/Library/CloudStorage/OneDrive-个人/文档/记账-2026.xlsm",
    ]
    
    all_expenses = []
    all_incomes = []
    
    for filepath in files:
        if not os.path.exists(filepath):
            print(f"文件不存在: {filepath}")
            continue
        
        print(f"正在解析: {filepath} ...")
        expenses, incomes = parse_excel(filepath)
        print(f"  支出: {len(expenses)} 条, 收入: {len(incomes)} 条")
        all_expenses.extend(expenses)
        all_incomes.extend(incomes)
    
    print(f"\n总计: 支出 {len(all_expenses)} 条, 收入 {len(all_incomes)} 条")
    
    backup = build_backup_json(all_expenses, all_incomes)
    
    output_path = sys.argv[1] if len(sys.argv) > 1 else "ledgerai-current.ledgerai.json"
    
    with open(output_path, "w", encoding="utf-8") as f:
        json.dump(backup, f, ensure_ascii=False, indent=2)
    
    print(f"备份文件已生成: {output_path}")
    print(f"  分类: {len(backup['categories'])} 个")
    print(f"  交易: {len(backup['transactions'])} 条")


if __name__ == "__main__":
    main()
