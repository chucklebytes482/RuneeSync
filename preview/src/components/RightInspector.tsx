import React, { useState } from 'react';
import { Check, Copy } from 'lucide-react';
import {
  FeatureSpec,
  PreviewLang,
  REPO_INFO,
  SubComponentSpec,
} from '../data/appCatalog';
import { copyToClipboard } from '../utils/clipboard';

interface RightInspectorProps {
  feature: FeatureSpec;
  selectedSubId: string | null;
  onSelectSub: (subId: string | null) => void;
  draftNote: string;
  onDraftNoteChange: (val: string) => void;
  onCopyPrompt: () => void;
  copiedPrompt: boolean;
  lang: PreviewLang;
}

export const RightInspector: React.FC<RightInspectorProps> = ({
  feature,
  selectedSubId,
  onSelectSub,
  draftNote,
  onDraftNoteChange,
  onCopyPrompt,
  copiedPrompt,
  lang,
}) => {
  const [copiedKey, setCopiedKey] = useState<string | null>(null);

  const activeSub: SubComponentSpec | null =
    feature.subComponents.find((s) => s.id === selectedSubId) ?? null;

  const targetComposable = activeSub ? activeSub.composable : feature.composable;
  const targetFilePath = activeSub ? activeSub.filePath : feature.filePath;
  const targetLine = activeSub ? activeSub.line : feature.line;
  const targetTags =
    activeSub && activeSub.testTags.length > 0
      ? activeSub.testTags
      : feature.testTags;

  const copyText = async (key: string, text: string) => {
    const ok = await copyToClipboard(text);
    if (ok) {
      setCopiedKey(key);
      window.setTimeout(() => setCopiedKey(null), 1400);
    }
  };

  return (
    <aside className="flex flex-col h-full bg-[var(--studio-surface)] border-l border-[var(--studio-border)]">
      <div className="flex-1 overflow-y-auto studio-scroll divide-y divide-[var(--studio-border)]">
        {/* Section 1: Fix Command Builder (Top of Inspector) */}
        <section className="p-4 space-y-2.5">
          <h3 className="text-xs font-semibold text-[var(--studio-text)]">
            {lang === 'id' ? 'Perintah Perbaikan' : 'Fix Prompt'}
          </h3>

          <textarea
            rows={3}
            value={draftNote}
            onChange={(e) => onDraftNoteChange(e.target.value)}
            placeholder={
              lang === 'id'
                ? `Tulis perbaikan untuk ${targetComposable}…`
                : `Write fix instruction for ${targetComposable}…`
            }
            className="w-full p-2.5 text-xs rounded-lg bg-[var(--studio-surface-muted)] border border-[var(--studio-border)] text-[var(--studio-text)] placeholder:text-[var(--studio-text-muted)] focus:outline-none focus:border-[var(--studio-accent)] resize-none"
          />

          <button
            type="button"
            onClick={onCopyPrompt}
            className="w-full inline-flex items-center justify-center gap-1.5 h-9 px-3 rounded-lg text-xs font-medium bg-[var(--studio-accent)] text-[var(--studio-accent-contrast)] hover:opacity-90 whitespace-nowrap"
          >
            {copiedPrompt ? (
              <Check className="w-3.5 h-3.5" />
            ) : (
              <Copy className="w-3.5 h-3.5" />
            )}
            <span>
              {copiedPrompt
                ? lang === 'id'
                  ? 'Tersalin'
                  : 'Copied'
                : lang === 'id'
                  ? 'Salin Perintah'
                  : 'Copy Prompt'}
            </span>
          </button>
        </section>

        {/* Section 2: Selected Target Metadata */}
        <section className="p-4 space-y-3">
          <div className="flex items-start justify-between gap-2">
            <div>
              <div className="text-xs font-medium text-[var(--studio-text-muted)]">
                {activeSub
                  ? lang === 'id'
                    ? 'Sub-komponen terpilih'
                    : 'Selected sub-component'
                  : lang === 'id'
                    ? 'Fungsi UI terpilih'
                    : 'Selected UI feature'}
              </div>
              <h2 className="mt-0.5 text-sm font-semibold text-[var(--studio-text)]">
                {activeSub
                  ? lang === 'id'
                    ? activeSub.labelId
                    : activeSub.labelEn
                  : lang === 'id'
                    ? feature.titleId
                    : feature.titleEn}
              </h2>
            </div>
            {activeSub && (
              <button
                type="button"
                onClick={() => onSelectSub(null)}
                className="text-xs text-[var(--studio-accent)] hover:underline whitespace-nowrap shrink-0"
              >
                {lang === 'id' ? 'Induk' : 'Parent'}
              </button>
            )}
          </div>

          <p className="text-xs leading-relaxed text-[var(--studio-text-muted)]">
            {activeSub
              ? lang === 'id'
                ? activeSub.noteId
                : activeSub.noteEn
              : lang === 'id'
                ? feature.descriptionId
                : feature.descriptionEn}
          </p>

          <div className="space-y-2 pt-1">
            <div className="flex items-center justify-between gap-2 text-xs">
              <span className="text-[var(--studio-text-muted)] shrink-0">
                @Composable
              </span>
              <button
                type="button"
                onClick={() => copyText('composable', targetComposable)}
                className="inline-flex items-center gap-1.5 font-mono text-[11px] text-[var(--studio-text)] hover:text-[var(--studio-accent)] truncate"
                title={targetComposable}
              >
                <span className="truncate">{targetComposable}</span>
                {copiedKey === 'composable' ? (
                  <Check className="w-3 h-3 text-emerald-600 shrink-0" />
                ) : (
                  <Copy className="w-3 h-3 text-[var(--studio-text-muted)] shrink-0" />
                )}
              </button>
            </div>

            <div className="flex items-center justify-between gap-2 text-xs">
              <span className="text-[var(--studio-text-muted)] shrink-0">
                {lang === 'id' ? 'Berkas' : 'Source'}
              </span>
              <button
                type="button"
                onClick={() =>
                  copyText('path', `${targetFilePath}:${targetLine}`)
                }
                className="inline-flex items-center gap-1.5 font-mono text-[11px] text-[var(--studio-text)] hover:text-[var(--studio-accent)] truncate text-right"
                title={`${targetFilePath}:${targetLine}`}
              >
                <span className="truncate">
                  {targetFilePath.replace(`${REPO_INFO.sourcePrefix}/`, '')}:
                  {targetLine}
                </span>
                {copiedKey === 'path' ? (
                  <Check className="w-3 h-3 text-emerald-600 shrink-0" />
                ) : (
                  <Copy className="w-3 h-3 text-[var(--studio-text-muted)] shrink-0" />
                )}
              </button>
            </div>
          </div>

          <div className="pt-1">
            <div className="text-xs text-[var(--studio-text-muted)] mb-1.5">
              testTag ({targetTags.length})
            </div>
            {targetTags.length === 0 ? (
              <div className="text-xs text-[var(--studio-text-muted)] italic">
                {lang === 'id'
                  ? 'Tidak ada testTag khusus pada bagian ini.'
                  : 'No dedicated testTag on this element.'}
              </div>
            ) : (
              <div className="flex flex-wrap gap-1.5">
                {targetTags.map((tag) => (
                  <button
                    key={tag}
                    type="button"
                    onClick={() => copyText(`tag-${tag}`, tag)}
                    className="inline-flex items-center gap-1 px-2 py-1 rounded bg-[var(--studio-surface-muted)] border border-[var(--studio-border)] font-mono text-[11px] text-[var(--studio-text)] hover:border-[var(--studio-accent)] transition-colors"
                  >
                    <span>{tag}</span>
                    {copiedKey === `tag-${tag}` && (
                      <Check className="w-3 h-3 text-emerald-600" />
                    )}
                  </button>
                ))}
              </div>
            )}
          </div>
        </section>

        {/* Section 3: Sub-Components List */}
        <section className="p-4 space-y-2">
          <div className="flex items-center justify-between">
            <h3 className="text-xs font-semibold text-[var(--studio-text)]">
              {lang === 'id'
                ? `Sub-komponen (${feature.subComponents.length})`
                : `Sub-components (${feature.subComponents.length})`}
            </h3>
            <span className="text-[11px] text-[var(--studio-text-muted)]">
              {lang === 'id' ? 'Ketuk untuk sorot' : 'Click to inspect'}
            </span>
          </div>
          <div className="space-y-1">
            {feature.subComponents.map((sub) => {
              const active = sub.id === selectedSubId;
              return (
                <button
                  key={sub.id}
                  type="button"
                  onClick={() => onSelectSub(active ? null : sub.id)}
                  className={`w-full text-left px-2.5 py-2 rounded-md border text-xs transition-colors ${
                    active
                      ? 'bg-[var(--studio-surface-muted)] border-[var(--studio-accent)]'
                      : 'border-[var(--studio-border)] hover:bg-[var(--studio-surface-muted)]/60'
                  }`}
                >
                  <div className="font-medium text-[var(--studio-text)]">
                    {lang === 'id' ? sub.labelId : sub.labelEn}
                  </div>
                  <div className="mt-0.5 font-mono text-[11px] text-[var(--studio-text-muted)] truncate">
                    {sub.composable} · :{sub.line}
                  </div>
                </button>
              );
            })}
          </div>
        </section>

        {/* Section 4: Related Logic */}
        <section className="p-4 space-y-2">
          <h3 className="text-xs font-semibold text-[var(--studio-text)]">
            {lang === 'id' ? 'Logika Terkait' : 'Related Logic'}
          </h3>
          <div className="space-y-2">
            {feature.relatedLogic.map((ref) => (
              <div key={ref.symbol} className="text-xs space-y-0.5">
                <div className="font-mono text-[11px] text-[var(--studio-accent)] break-all">
                  {ref.symbol}
                </div>
                <div className="text-[11px] text-[var(--studio-text-muted)]">
                  {lang === 'id' ? ref.roleId : ref.roleEn}
                </div>
              </div>
            ))}
          </div>
        </section>
      </div>
    </aside>
  );
};
