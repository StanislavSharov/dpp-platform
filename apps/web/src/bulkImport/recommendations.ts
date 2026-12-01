import type { MappingRow, MappingTarget } from './bulkImportTypes';

export function recommendationStatus(rows: MappingRow[], targets: MappingTarget[], suggestion: MappingRow) {
  const row = rows.find(item => item.source === suggestion.source);
  if (!row || !targets.some(target => target.value === suggestion.target)) return 'Unsupported mapping';
  if (row.target === suggestion.target) return 'Applied';
  if (row.target) return 'Source already mapped. Edit its dropdown to replace it.';
  if (rows.some(item => item.target === suggestion.target)) return 'Target already used by another column.';
  if (suggestion.target.startsWith('passport.') && rows.some(item => item.source !== row.source && !item.target && item.source === suggestion.target.slice('passport.'.length))) return 'Target conflicts with a retained original header.';
  return 'Available';
}

export function applyRecommendations(rows: MappingRow[], targets: MappingTarget[], suggestions: MappingRow[]) {
  const next = rows.map(row => ({ ...row }));
  for (const suggestion of suggestions) {
    // Ambiguous suggestions require a deliberate, individual choice.
    if (suggestions.some(other => other !== suggestion && (other.source === suggestion.source || other.target === suggestion.target))) continue;
    if (recommendationStatus(next, targets, suggestion) === 'Available') next.find(row => row.source === suggestion.source)!.target = suggestion.target;
  }
  return next;
}
