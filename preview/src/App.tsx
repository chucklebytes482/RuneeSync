import React, { useEffect, useMemo, useState } from 'react';
import { X } from 'lucide-react';
import {
  FEATURES,
  FeatureCategory,
  PreviewLang,
  PreviewTheme,
  REPO_INFO,
  SimControlsState,
} from './data/appCatalog';
import { LeftSidebar } from './components/LeftSidebar';
import { PhoneFrame } from './components/PhoneFrame';
import { RightInspector } from './components/RightInspector';
import { GuideView } from './components/GuideView';
import { copyToClipboard } from './utils/clipboard';

const DEFAULT_SIM_STATE: SimControlsState = {
  driveConnected: true,
  allFilesGranted: true,
  isOffline: false,
  showUploadMenu: false,
  githubSelectionMode: false,
  mdMode: 'read',
  imgMode: 'raster',
  dialogVariant: 'create',
  patChecking: false,
  patError: false,
};

const detectSystemTheme = (): PreviewTheme =>
  typeof window !== 'undefined' &&
  window.matchMedia?.('(prefers-color-scheme: dark)').matches
    ? 'dark'
    : 'light';

const detectSystemLang = (): PreviewLang => {
  if (typeof navigator === 'undefined') return 'en';
  const raw = (navigator.languages?.[0] ?? navigator.language ?? '').toLowerCase();
  return raw === 'id' ||
    raw.startsWith('id-') ||
    raw === 'in' ||
    raw.startsWith('in-')
    ? 'id'
    : 'en';
};

export default function App() {
  const [theme, setTheme] = useState<PreviewTheme>(detectSystemTheme);
  const [lang, setLang] = useState<PreviewLang>(detectSystemLang);
  const [categoryFilter, setCategoryFilter] = useState<FeatureCategory | 'all'>('all');
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedFeatureId, setSelectedFeatureId] = useState<string>(FEATURES[0].id);
  const [selectedSubId, setSelectedSubId] = useState<string | null>(null);
  const [draftNote, setDraftNote] = useState('');
  const [copiedPrompt, setCopiedPrompt] = useState(false);
  const [manualPromptText, setManualPromptText] = useState<string | null>(null);
  const [mobilePane, setMobilePane] = useState<'catalog' | 'preview' | 'inspector'>('preview');

  const [sim, setSim] = useState<SimControlsState>(DEFAULT_SIM_STATE);

  useEffect(() => {
    const mq = window.matchMedia?.('(prefers-color-scheme: dark)');
    if (!mq) return;
    const onThemeChange = (e: MediaQueryListEvent) =>
      setTheme(e.matches ? 'dark' : 'light');
    mq.addEventListener('change', onThemeChange);
    return () => mq.removeEventListener('change', onThemeChange);
  }, []);

  useEffect(() => {
    const onLangChange = () => setLang(detectSystemLang());
    window.addEventListener('languagechange', onLangChange);
    return () => window.removeEventListener('languagechange', onLangChange);
  }, []);

  useEffect(() => {
    const root = document.documentElement;
    if (theme === 'dark') {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }
  }, [theme]);

  const filteredFeatures = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return FEATURES.filter((f) => {
      if (categoryFilter !== 'all' && f.category !== categoryFilter) {
        return false;
      }
      if (!q) return true;
      const haystack = [
        f.titleId,
        f.titleEn,
        f.composable,
        f.filePath,
        ...f.testTags,
        ...f.subComponents.flatMap((s) => [s.labelId, s.labelEn, s.composable, ...s.testTags]),
      ]
        .join(' ')
        .toLowerCase();
      return haystack.includes(q);
    });
  }, [categoryFilter, searchQuery]);

  const selectedFeature = useMemo(
    () => FEATURES.find((f) => f.id === selectedFeatureId) ?? FEATURES[0],
    [selectedFeatureId]
  );

  const handleSelectFeature = (id: string) => {
    const spec = FEATURES.find((f) => f.id === id);
    setSelectedFeatureId(id);
    setSelectedSubId(null);
    setMobilePane('preview');
    setSim(() => ({
      ...DEFAULT_SIM_STATE,
      ...spec?.simPreset,
    }));
  };

  const handleSelectSub = (subId: string | null) => {
    setSelectedSubId(subId);
    if (!subId) return;
    if (subId === 'dlg-new-folder') {
      setSim((prev) => ({ ...prev, dialogVariant: 'create' }));
    } else if (subId === 'dlg-rename') {
      setSim((prev) => ({ ...prev, dialogVariant: 'rename' }));
    } else if (subId === 'dlg-delete') {
      setSim((prev) => ({ ...prev, dialogVariant: 'delete' }));
    } else if (subId === 'dlg-disconnect') {
      setSim((prev) => ({ ...prev, dialogVariant: 'disconnect' }));
    } else if (subId === 'md-editor-area') {
      setSim((prev) => ({
        ...prev,
        mdMode: prev.mdMode === 'saving' ? 'saving' : 'edit',
      }));
    } else if (subId === 'md-reader') {
      setSim((prev) => ({
        ...prev,
        mdMode: prev.mdMode === 'plain' ? 'plain' : 'read',
      }));
    } else if (subId === 'github-selection-bar') {
      setSim((prev) => ({ ...prev, githubSelectionMode: true }));
    }
  };

  const buildPromptText = () => {
    const activeSub =
      selectedFeature.subComponents.find((s) => s.id === selectedSubId) ?? null;
    const targetComposable = activeSub
      ? activeSub.composable
      : selectedFeature.composable;
    const targetFilePath = activeSub
      ? activeSub.filePath
      : selectedFeature.filePath;
    const targetLine = activeSub ? activeSub.line : selectedFeature.line;
    const targetTags =
      activeSub && activeSub.testTags.length > 0
        ? activeSub.testTags
        : selectedFeature.testTags;

    const featureTitle =
      lang === 'id' ? selectedFeature.titleId : selectedFeature.titleEn;
    const targetTitle = activeSub
      ? `${featureTitle} › ${lang === 'id' ? activeSub.labelId : activeSub.labelEn}`
      : featureTitle;
    const tags =
      targetTags.length > 0 ? ` | testTag: ${targetTags.join(', ')}` : '';

    const note = draftNote.trim();

    return [
      `Repo: ${REPO_INFO.owner}/${REPO_INFO.repo} (${REPO_INFO.branch} @ ${REPO_INFO.commit})`,
      `Package: ${REPO_INFO.packageName}`,
      '',
      lang === 'id' ? 'Perintah perbaikan UI:' : 'UI fix instruction:',
      `1. [${targetTitle}] ${targetComposable} (${targetFilePath}:${targetLine}${tags})`,
      note ? `   -> ${note}` : '   -> ',
    ].join('\n');
  };

  const handleCopyPrompt = async () => {
    const text = buildPromptText();
    const ok = await copyToClipboard(text);
    if (ok) {
      setCopiedPrompt(true);
      window.setTimeout(() => setCopiedPrompt(false), 1600);
    } else {
      setManualPromptText(text);
    }
  };

  const isGuideMode =
    typeof window !== 'undefined' &&
    new URLSearchParams(window.location.search).get('guide') === '1';

  if (isGuideMode) {
    return <GuideView theme={theme} lang={lang} />;
  }

  return (
    <div className="h-dvh flex flex-col bg-[var(--studio-bg)] text-[var(--studio-text)] overflow-hidden">
      {/* Mobile Pane Switcher */}
      <div className="lg:hidden grid grid-cols-3 border-b border-[var(--studio-border)] bg-[var(--studio-surface)] shrink-0">
        {(
          [
            { id: 'catalog', label: lang === 'id' ? 'Katalog' : 'Catalog' },
            { id: 'preview', label: lang === 'id' ? 'Pratinjau' : 'Preview' },
            { id: 'inspector', label: lang === 'id' ? 'Inspektor' : 'Inspector' },
          ] as const
        ).map((tab) => (
          <button
            key={tab.id}
            type="button"
            onClick={() => setMobilePane(tab.id)}
            className={`h-10 text-xs font-medium border-b-2 ${
              mobilePane === tab.id
                ? 'border-[var(--studio-accent)] text-[var(--studio-text)]'
                : 'border-transparent text-[var(--studio-text-muted)]'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {/* Main 3-Column Studio Grid */}
      <div className="flex-1 min-h-0 grid grid-cols-1 lg:grid-cols-[290px_1fr_370px]">
        <div
          className={`min-h-0 ${mobilePane === 'catalog' ? 'block' : 'hidden'} lg:block`}
        >
          <LeftSidebar
            features={filteredFeatures}
            selectedFeatureId={selectedFeature.id}
            onSelectFeature={handleSelectFeature}
            categoryFilter={categoryFilter}
            onCategoryChange={setCategoryFilter}
            searchQuery={searchQuery}
            onSearchChange={setSearchQuery}
            lang={lang}
          />
        </div>

        {/* Center Canvas */}
        <main
          className={`min-h-0 flex flex-col overflow-hidden ${
            mobilePane === 'preview' ? 'flex' : 'hidden'
          } lg:flex`}
        >
          {/* Phone Stage */}
          <div className="flex-1 min-h-0 overflow-y-auto studio-scroll p-2.5 sm:p-4 flex flex-col items-center">
            <PhoneFrame
              featureId={selectedFeature.id}
              selectedSubId={selectedSubId}
              onSelectSub={handleSelectSub}
              onSelectFeature={handleSelectFeature}
              theme={theme}
              lang={lang}
              showHotspots={true}
              sim={sim}
              setSim={setSim}
            />
          </div>
        </main>

        <div
          className={`min-h-0 ${mobilePane === 'inspector' ? 'block' : 'hidden'} lg:block`}
        >
          <RightInspector
            feature={selectedFeature}
            selectedSubId={selectedSubId}
            onSelectSub={handleSelectSub}
            draftNote={draftNote}
            onDraftNoteChange={setDraftNote}
            onCopyPrompt={handleCopyPrompt}
            copiedPrompt={copiedPrompt}
            lang={lang}
          />
        </div>
      </div>

      {manualPromptText !== null && (
        <div
          className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4"
          onClick={() => setManualPromptText(null)}
        >
          <div
            className="w-full max-w-lg rounded-2xl border border-[var(--studio-border)] bg-[var(--studio-surface)] p-4 space-y-3 shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between gap-2">
              <h3 className="text-sm font-semibold text-[var(--studio-text)]">
                {lang === 'id' ? 'Salin Perintah' : 'Copy Prompt'}
              </h3>
              <button
                type="button"
                onClick={() => setManualPromptText(null)}
                className="p-1 text-[var(--studio-text-muted)] hover:text-[var(--studio-text)]"
                aria-label={lang === 'id' ? 'Tutup' : 'Close'}
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <p className="text-xs text-[var(--studio-text-muted)]">
              {lang === 'id'
                ? 'Akses clipboard otomatis dibatasi browser; pilih lalu salin teks di bawah ini.'
                : 'Automatic clipboard access is restricted; copy the selected prompt below.'}
            </p>
            <textarea
              readOnly
              rows={8}
              value={manualPromptText}
              onFocus={(e) => e.currentTarget.select()}
              autoFocus
              className="w-full p-3 rounded-lg border border-[var(--studio-border)] bg-[var(--studio-surface-muted)] font-mono text-xs text-[var(--studio-text)] focus:outline-none"
            />
          </div>
        </div>
      )}
    </div>
  );
}
