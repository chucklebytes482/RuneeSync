import React from 'react';
import { Search, X } from 'lucide-react';
import {
  FeatureCategory,
  FeatureSpec,
  PreviewLang,
} from '../data/appCatalog';

interface LeftSidebarProps {
  features: FeatureSpec[];
  selectedFeatureId: string;
  onSelectFeature: (featureId: string) => void;
  categoryFilter: FeatureCategory | 'all';
  onCategoryChange: (cat: FeatureCategory | 'all') => void;
  searchQuery: string;
  onSearchChange: (q: string) => void;
  lang: PreviewLang;
}

export const LeftSidebar: React.FC<LeftSidebarProps> = ({
  features,
  selectedFeatureId,
  onSelectFeature,
  categoryFilter,
  onCategoryChange,
  searchQuery,
  onSearchChange,
  lang,
}) => {
  const categories: { id: FeatureCategory | 'all'; label: string }[] = [
    { id: 'all', label: lang === 'id' ? 'Semua' : 'All' },
    { id: 'screen', label: lang === 'id' ? 'Layar' : 'Screens' },
    { id: 'dialog', label: 'Dialog' },
    { id: 'component', label: lang === 'id' ? 'Komponen' : 'Components' },
  ];

  const categoryLabel = (cat: FeatureCategory) => {
    if (cat === 'screen') return lang === 'id' ? 'Layar' : 'Screen';
    if (cat === 'dialog') return 'Dialog';
    return lang === 'id' ? 'Komponen' : 'Component';
  };

  return (
    <aside className="flex flex-col h-full bg-[var(--studio-surface)] border-r border-[var(--studio-border)] select-none">
      <div className="p-3 border-b border-[var(--studio-border)] space-y-2.5">
        <div className="relative">
          <Search
            className="w-4 h-4 text-[var(--studio-text-muted)] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none"
            aria-hidden="true"
          />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => onSearchChange(e.target.value)}
            placeholder={
              lang === 'id'
                ? 'Cari fungsi, @Composable, testTag…'
                : 'Search feature, @Composable, testTag…'
            }
            className="w-full h-9 pl-9 pr-8 text-xs rounded-lg bg-[var(--studio-surface-muted)] border border-[var(--studio-border)] text-[var(--studio-text)] placeholder:text-[var(--studio-text-muted)] focus:outline-none focus:border-[var(--studio-accent)] transition-colors"
          />
          {searchQuery && (
            <button
              type="button"
              onClick={() => onSearchChange('')}
              aria-label={lang === 'id' ? 'Bersihkan pencarian' : 'Clear search'}
              className="absolute right-2 top-1/2 -translate-y-1/2 p-1 text-[var(--studio-text-muted)] hover:text-[var(--studio-text)]"
            >
              <X className="w-3.5 h-3.5" />
            </button>
          )}
        </div>

        <div className="flex items-center gap-1 p-1 rounded-lg bg-[var(--studio-surface-muted)] overflow-x-auto no-scrollbar">
          {categories.map((cat) => {
            const active = categoryFilter === cat.id;
            return (
              <button
                key={cat.id}
                type="button"
                onClick={() => onCategoryChange(cat.id)}
                className={`shrink-0 flex-auto h-7 px-2.5 text-xs font-medium rounded-md whitespace-nowrap transition-colors ${
                  active
                    ? 'bg-[var(--studio-surface)] text-[var(--studio-text)] shadow-xs border border-[var(--studio-border)]'
                    : 'text-[var(--studio-text-muted)] hover:text-[var(--studio-text)]'
                }`}
              >
                {cat.label}
              </button>
            );
          })}
        </div>
      </div>

      <div className="flex-1 overflow-y-auto studio-scroll p-2 space-y-1">
        {features.length === 0 ? (
          <div className="px-3 py-8 text-center text-xs text-[var(--studio-text-muted)]">
            {lang === 'id'
              ? 'Tidak ada fungsi yang cocok dengan filter.'
              : 'No features match the current filter.'}
          </div>
        ) : (
          features.map((feat) => {
            const isSelected = feat.id === selectedFeatureId;
            return (
              <button
                key={feat.id}
                type="button"
                onClick={() => onSelectFeature(feat.id)}
                className={`w-full text-left px-3 py-2.5 rounded-lg transition-colors border ${
                  isSelected
                    ? 'bg-[var(--studio-surface-muted)] border-[var(--studio-accent)]'
                    : 'bg-transparent border-transparent hover:bg-[var(--studio-surface-muted)]/60'
                }`}
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="text-[13px] font-medium leading-snug text-[var(--studio-text)] line-clamp-1">
                    {lang === 'id' ? feat.titleId : feat.titleEn}
                  </span>
                </div>
                <div className="mt-1 font-mono text-[11px] text-[var(--studio-accent)] truncate">
                  {feat.composable}
                </div>
                <div className="mt-1 flex items-center gap-1.5 text-[11px] text-[var(--studio-text-muted)] tabular-nums">
                  <span>{categoryLabel(feat.category)}</span>
                  <span aria-hidden="true">·</span>
                  <span>
                    {feat.subComponents.length}{' '}
                    {lang === 'id' ? 'bagian' : 'parts'}
                  </span>
                  <span aria-hidden="true">·</span>
                  <span>{feat.testTags.length} testTag</span>
                </div>
              </button>
            );
          })
        )}
      </div>
    </aside>
  );
};
