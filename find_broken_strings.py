#!/usr/bin/env python3
# -*- coding: utf-8 -*-
import os
import re

files_to_check = [
    r"app\src\main\java\com\alvin\pulselink\presentation\auth\LoginScreen.kt",
    r"app\src\main\java\com\alvin\pulselink\presentation\caregiver\senior\LinkSeniorScreen.kt",
    r"app\src\main\java\com\alvin\pulselink\presentation\caregiver\senior\ManageSeniorsScreen.kt",
    r"app\src\main\java\com\alvin\pulselink\presentation\caregiver\settings\CareSettingsScreen.kt",
    r"app\src\main\java\com\alvin\pulselink\presentation\senior\settings\SettingsScreen.kt"
]

for filepath in files_to_check:
    if not os.path.exists(filepath):
        continue
    
    print(f"\n=== Checking {os.path.basename(filepath)} ===")
    
    with open(filepath, 'r', encoding='utf-8', errors='replace') as f:
        lines = f.readlines()
    
    for i, line in enumerate(lines, 1):
        # Look for replacement character (�) near quotes
        if '�' in line and ('"' in line or "'" in line):
            print(f"Line {i}: {line.rstrip()}")
        
        # Look for Chinese text followed by �
        if re.search(r'[\u4e00-\u9fff]+.*�', line):
            print(f"Line {i} (Chinese+�): {line.rstrip()}")
        
        # Look for unclosed strings with Chinese
        if re.search(r'"[^"]*[\u4e00-\u9fff][^"]*$', line) and '//' not in line[:line.find('"')]:
            print(f"Line {i} (Unclosed?): {line.rstrip()}")

print("\n=== Done ===")
