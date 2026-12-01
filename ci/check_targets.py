#!/usr/bin/env python3
"""Check that the CI contract matches the repository before any matrix cell runs.

Usage: check_targets.py REPO_ROOT

1. Every adapter project (mc-*) included by mod/settings.gradle is an implemented target in ci/targets.json,
   and every implemented target is included, so a new adapter cannot ship without its CI cell.
2. ci/targets.json gradle_host_java matches the Java host guard in mod/build.gradle.
3. Each implemented target's registry expectation file lists exactly the blocks, items and block-entity types
   that the adapter's registry sources register.
"""
import json
import re
import sys
from pathlib import Path


def registered(adapter):
    registry = adapter / 'src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/registry'
    blocks_src = (registry / 'ModBlocks.java').read_text()
    blocks = set(re.findall(r'\bregister(?:BlockOnly)?\("([a-z0-9_]+)"', blocks_src))
    items = set(re.findall(r'\bregister\("([a-z0-9_]+)"', blocks_src))
    items |= set(re.findall(r'\bregister\("([a-z0-9_]+)"', (registry / 'ModItems.java').read_text()))
    block_entities = set(re.findall(r'UKTicketingMod\.id\("([a-z0-9_]+)"\)', (registry / 'ModBlockEntities.java').read_text()))
    components = registry / 'ModDataComponents.java'
    data_components = set(re.findall(r'DATA_COMPONENT_TYPE\s*,\s*UKTicketingMod\.id\("([a-z0-9_]+)"\)', components.read_text())) \
        if components.exists() else set()
    rules_src = (registry / 'ModGameRules.java').read_text() if (registry / 'ModGameRules.java').exists() else ''
    game_rules = set()
    for name, default, low, high in re.findall(
            r'GameRuleRegistry\.register\(\s*"([^"]+)"[\s\S]*?createIntRule\(\s*(-?\d+)\s*,\s*(-?\d+)\s*,\s*(-?\d+)\s*\)', rules_src):
        game_rules.add(f'{name} {default} {low} {high}')
    for default, low, high, name in re.findall(
            r'GameRuleBuilder\.forInteger\(\s*(-?\d+)\s*\)[\s\S]*?\.range\(\s*(-?\d+)\s*,\s*(-?\d+)\s*\)[\s\S]*?'
            r'buildAndRegister\(\s*UKTicketingMod\.id\("([a-z0-9_]+)"\)\s*\)', rules_src):
        game_rules.add(f'uk-ticketing-mod:{name} {default} {low} {high}')
    declared = rules_src.count('GameRuleRegistry.register(') + rules_src.count('buildAndRegister(')
    if declared != len(game_rules):
        game_rules.add(f'UNPARSED: {declared} game-rule registrations, {len(game_rules)} parsed')
    return {'block': blocks, 'item': items, 'block_entity': block_entities, 'data_component': data_components,
            'game_rule': game_rules}


def expected(path):
    kinds = {'block': set(), 'item': set(), 'block_entity': set(), 'data_component': set(), 'game_rule': set()}
    for line in path.read_text().splitlines():
        if line.strip() and not line.startswith('#'):
            kind, identifier, *rest = line.split()
            kinds[kind].add(' '.join([identifier, *rest]) if kind == 'game_rule' else identifier)
    return kinds


def main(root):
    root = Path(root)
    targets = json.loads((root / 'ci/targets.json').read_text())
    settings = (root / 'mod/settings.gradle').read_text()
    included = set(re.findall(r"'(mc-[^']+)'", settings))
    implemented = {target['project'] for target in targets['implemented']}
    planned = {target['project'] for target in targets['planned']}
    errors = []
    for project in sorted(included - implemented):
        errors.append(f'{project} is included by settings.gradle but has no implemented CI target')
    for project in sorted(implemented - included):
        errors.append(f'{project} is an implemented CI target but is not included by settings.gradle')
    for project in sorted(implemented & planned):
        errors.append(f'{project} is listed as both implemented and planned')
    guard = re.search(r'JavaVersion\.current\(\)\s*!=\s*JavaVersion\.VERSION_(\d+)', (root / 'mod/build.gradle').read_text())
    if guard is None:
        errors.append('mod/build.gradle has no JavaVersion.current() host guard')
    elif guard.group(1) != targets.get('gradle_host_java'):
        errors.append(f"gradle_host_java {targets.get('gradle_host_java')!r} differs from the mod/build.gradle host guard {guard.group(1)!r}")
    for target in targets['implemented']:
        if target.get('package_task') not in ('remapJar', 'jar'):
            errors.append(f"{target['project']}: package_task must be 'remapJar' or 'jar'")
        if target.get('installed_runtime') not in ('enabled', 'disabled-pending-review'):
            errors.append(f"{target['project']}: installed_runtime must be 'enabled' or 'disabled-pending-review'")
        actual = registered(root / 'mod' / target['project'])
        wanted = expected(root / target['registry'])
        for kind in actual:
            for identifier in sorted(actual[kind] - wanted[kind]):
                errors.append(f"{target['project']}: {kind} {identifier} is registered but missing from {target['registry']}")
            for identifier in sorted(wanted[kind] - actual[kind]):
                errors.append(f"{target['project']}: {kind} {identifier} is expected but not registered")
    print(f"gradle host: Java {targets.get('gradle_host_java')}")
    print(f'implemented: {sorted(implemented)}; planned (no CI cell): {sorted(planned)}')
    for error in errors:
        print('ERROR ' + error)
    return 1 if errors else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1]))
