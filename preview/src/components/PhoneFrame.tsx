import React, { useRef, useState } from 'react';
import {
  AlarmClock,
  AlarmClockOff,
  ArrowLeft,
  ArrowUp,
  BatteryFull,
  Check,
  ChevronDown,
  ChevronUp,
  Copy,
  Download,
  FileText,
  Folder,
  FolderInput,
  FolderPlus,
  Home,
  Link2,
  Link2Off,
  Pencil,
  RefreshCw,
  Search,
  Signal,
  Trash2,
  Upload,
  Wifi,
  X,
  ZoomIn,
  ZoomOut,
} from 'lucide-react';
import {
  APP_PALETTE,
  FEATURES,
  PreviewLang,
  PreviewTheme,
  REPO_INFO,
  SimControlsState,
  STRINGS,
} from '../data/appCatalog';
import { copyToClipboard } from '../utils/clipboard';

export type { SimControlsState };

interface PhoneFrameProps {
  featureId: string;
  selectedSubId: string | null;
  onSelectSub: (subId: string) => void;
  onSelectFeature: (featureId: string) => void;
  theme: PreviewTheme;
  lang: PreviewLang;
  showHotspots: boolean;
  sim: SimControlsState;
  setSim: React.Dispatch<React.SetStateAction<SimControlsState>>;
}

/** Exact 3-ribbon triangle from BrandIcons.kt */
const GoogleDriveIcon: React.FC<{ color: string; size?: number }> = ({
  color,
  size = 18,
}) => (
  <svg
    width={size}
    height={size}
    viewBox="0 0 24 24"
    fill={color}
    aria-hidden="true"
  >
    <path d="M8.35 3.2L1.85 14.45L5.15 20.15L11.65 8.9Z" />
    <path d="M15.65 3.2L9.15 3.2L15.65 14.45L22.15 14.45Z" />
    <path d="M8.85 15.2L5.85 20.4L18.85 20.4L21.85 15.2Z" />
  </svg>
);

/** Exact GitHub Octocat mark from BrandIcons.kt */
const GitHubIcon: React.FC<{ color: string; size?: number }> = ({
  color,
  size = 18,
}) => (
  <svg
    width={size}
    height={size}
    viewBox="0 0 24 24"
    fill={color}
    aria-hidden="true"
  >
    <path d="M12.0 1.8C6.364 1.8 1.8 6.364 1.8 12.0C1.8 16.513 4.72 20.326 8.774 21.677C9.284 21.767 9.476 21.46 9.476 21.193C9.476 20.951 9.463 20.147 9.463 19.293C6.9 19.765 6.237 18.668 6.033 18.095C5.918 17.801 5.421 16.896 4.987 16.654C4.63 16.462 4.12 15.991 4.975 15.978C5.778 15.965 6.352 16.718 6.543 17.023C7.461 18.566 8.927 18.133 9.514 17.865C9.603 17.202 9.871 16.756 10.164 16.501C7.894 16.246 5.523 15.366 5.523 11.464C5.523 10.355 5.918 9.437 6.569 8.723C6.466 8.468 6.109 7.423 6.67 6.02C6.67 6.02 7.525 5.753 9.476 7.066C10.292 6.836 11.159 6.721 12.025 6.721C12.893 6.721 13.76 6.836 14.575 7.066C16.526 5.74 17.38 6.02 17.38 6.02C17.941 7.423 17.584 8.468 17.482 8.723C18.133 9.437 18.528 10.343 18.528 11.464C18.528 15.379 16.144 16.246 13.874 16.501C14.244 16.82 14.563 17.431 14.563 18.388C14.563 19.752 14.55 20.849 14.55 21.193C14.55 21.46 14.741 21.779 15.251 21.677C19.391 20.289 22.2 16.39 22.2 12.0C22.2 6.364 17.635 1.8 12.0 1.8Z" />
  </svg>
);

const Hotspot: React.FC<{
  subId: string;
  selectedSubId: string | null;
  showHotspots: boolean;
  onSelect: (id: string) => void;
  accent: string;
  label?: string;
  children: React.ReactNode;
  className?: string;
}> = ({
  subId,
  selectedSubId,
  showHotspots,
  onSelect,
  accent,
  label,
  children,
  className = '',
}) => {
  const isSelected = selectedSubId === subId;
  return (
    <div
      onClick={(e) => {
        e.stopPropagation();
        onSelect(subId);
      }}
      title={label}
      className={`relative rounded-lg transition-all cursor-pointer ${className}`}
      style={{
        outline: isSelected
          ? `2px solid ${accent}`
          : showHotspots
            ? `1px dashed ${accent}88`
            : 'none',
        outlineOffset: isSelected ? '2px' : '1px',
      }}
    >
      {children}
    </div>
  );
};

export const PhoneFrame: React.FC<PhoneFrameProps> = ({
  featureId,
  selectedSubId,
  onSelectSub,
  onSelectFeature,
  theme,
  lang,
  showHotspots,
  sim,
  setSim,
}) => {
  const p = APP_PALETTE[theme];
  const s = STRINGS[lang];

  const [snackbar, setSnackbar] = useState<string | null>(null);
  const [scheduledFolders, setScheduledFolders] = useState<Record<string, boolean>>({
    Notes: true,
    Photos: false,
    Invoices: true,
  });
  const [githubExpanded, setGithubExpanded] = useState(true);
  const [browserSearch, setBrowserSearch] = useState('');
  const [selectedRefs, setSelectedRefs] = useState<string[]>([
    'docs/panduan.id.md',
  ]);
  const [mdDraft, setMdDraft] = useState(
    '# RuneeSync\n\nSinkron folder perangkat dengan GitHub dan Google Drive.\n\n- [x] Auto sync berkala\n- [ ] Tambah folder baru\n\n```bash\ngit pull --ff-only origin main\n```'
  );
  const [codeCopied, setCodeCopied] = useState(false);
  const [imgZoom, setImgZoom] = useState(1);
  const [patValue, setPatValue] = useState('github_pat_••••••••••••');
  const [queuedFolders, setQueuedFolders] = useState([
    'Documents/Notes',
    'Documents/Receipts',
  ]);
  const [mirrorChecked, setMirrorChecked] = useState(true);
  const [moveFolderDepth, setMoveFolderDepth] = useState<'root' | 'docs'>('docs');
  const [folderInput, setFolderInput] = useState('Archive2026');
  const [renameInput, setRenameInput] = useState('panduan-baru.id.md');
  const longPressTimerRef = useRef<number | null>(null);
  const skipNextClickRef = useRef(false);

  const clearLongPress = () => {
    if (longPressTimerRef.current !== null) {
      window.clearTimeout(longPressTimerRef.current);
      longPressTimerRef.current = null;
    }
  };

  const triggerSnack = (msg: string) => {
    setSnackbar(msg);
    window.setTimeout(() => {
      setSnackbar((cur) => (cur === msg ? null : cur));
    }, 2200);
  };

  const renderHomeDrive = () => (
    <div className="flex flex-col h-full">
      {/* TabRow */}
      <Hotspot
        subId="drive-tab-row"
        selectedSubId={selectedSubId}
        showHotspots={showHotspots}
        onSelect={onSelectSub}
        accent={p.primary}
      >
        <div
          className="grid grid-cols-2 border-b"
          style={{ borderColor: p.outline, backgroundColor: p.surface }}
        >
          <button
            type="button"
            onClick={() => onSelectFeature('home-drive')}
            className="flex flex-col items-center justify-center py-2.5 gap-1 border-b-2 text-xs font-medium"
            style={{ borderColor: p.driveAccent, color: p.text }}
          >
            <GoogleDriveIcon color={p.driveAccent} size={18} />
            <span>{s.tabDrive}</span>
          </button>
          <button
            type="button"
            onClick={() => onSelectFeature('home-github')}
            className="flex flex-col items-center justify-center py-2.5 gap-1 border-b-2 border-transparent text-xs font-medium"
            style={{ color: p.textSecondary }}
          >
            <GitHubIcon color={p.githubAccent} size={18} />
            <span>{s.tabGithub}</span>
          </button>
        </div>
      </Hotspot>

      {/* LazyColumn body */}
      <div className="flex-1 overflow-y-auto studio-scroll p-4 space-y-2.5">
        {sim.isOffline && (
          <div className="text-[13px]" style={{ color: p.text }}>
            {s.offline}
          </div>
        )}

        <Hotspot
          subId="drive-account-card"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
        >
          {!sim.driveConnected ? (
            <button
              type="button"
              onClick={() => setSim((prev) => ({ ...prev, driveConnected: true }))}
              className="px-5 h-10 rounded-full text-sm font-medium transition-opacity hover:opacity-90"
              style={{ backgroundColor: p.primary, color: p.onPrimary }}
            >
              {s.connectDrive}
            </button>
          ) : (
            <div
              onClick={() => onSelectFeature('browser-drive')}
              className="flex items-center min-h-[64px] px-3 rounded-xl border"
              style={{ borderColor: p.outline, backgroundColor: p.surface }}
            >
              <div className="flex-1 min-w-0 pr-2">
                <div className="text-sm font-medium truncate" style={{ color: p.text }}>
                  chucklebytes482@gmail.com
                </div>
                <div className="text-xs truncate" style={{ color: p.textSecondary }}>
                  Runee Drive
                </div>
              </div>
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  setSim((prev) => ({ ...prev, driveConnected: false }));
                }}
                aria-label="Disconnect Drive"
                className="p-2 rounded-full"
                style={{ color: p.textSecondary }}
              >
                <Link2Off className="w-4 h-4" />
              </button>
            </div>
          )}
        </Hotspot>

        <Hotspot
          subId="drive-guide-card"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
        >
          <div
            onClick={() => triggerSnack(REPO_INFO.guideUrl)}
            className="p-4 rounded-xl"
            style={{ backgroundColor: p.secondaryContainer }}
          >
            <div className="text-[15px] font-semibold" style={{ color: p.text }}>
              {s.guideTitle}
            </div>
            <div className="text-[13px] mt-1" style={{ color: p.textSecondary }}>
              {s.guideDesc}
            </div>
          </div>
        </Hotspot>

        {sim.driveConnected && (
          <>
            <Hotspot
              subId="device-section-header"
              selectedSubId={selectedSubId}
              showHotspots={showHotspots}
              onSelect={onSelectSub}
              accent={p.primary}
            >
              <div className="space-y-1.5 pt-1">
                <div
                  className="font-mono text-[11px] leading-4 break-all"
                  style={{ color: p.textSecondary }}
                >
                  {s.locationDocuments}
                </div>
                {!sim.allFilesGranted && (
                  <div className="space-y-1">
                    <div className="text-xs" style={{ color: p.error }}>
                      {s.needAllFiles}
                    </div>
                    <button
                      type="button"
                      onClick={() =>
                        setSim((prev) => ({ ...prev, allFilesGranted: true }))
                      }
                      className="h-10 px-2 text-sm font-medium rounded-lg"
                      style={{ color: p.primary }}
                    >
                      {s.grantAllFiles}
                    </button>
                  </div>
                )}
              </div>
            </Hotspot>

            {sim.allFilesGranted && (
              <Hotspot
                subId="device-folder-row"
                selectedSubId={selectedSubId}
                showHotspots={showHotspots}
                onSelect={onSelectSub}
                accent={p.primary}
                className="space-y-2"
              >
                {(['Notes', 'Photos', 'Invoices'] as const).map((name) => {
                  const scheduled = !!scheduledFolders[name];
                  return (
                    <div
                      key={name}
                      className="flex items-center min-h-[60px] px-2 rounded-xl border"
                      style={{ borderColor: p.outline, backgroundColor: p.surface }}
                    >
                      <div className="flex items-center gap-2.5 flex-1 min-w-0 px-2">
                        <Folder className="w-5 h-5 shrink-0" style={{ color: p.primary }} />
                        <span className="text-sm truncate" style={{ color: p.text }}>
                          {name}
                        </span>
                      </div>
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          setScheduledFolders((prev) => ({
                            ...prev,
                            [name]: !scheduled,
                          }));
                          triggerSnack(
                            (scheduled ? s.scheduleDisabled : s.scheduleEnabled).replace(
                              '{name}',
                              name
                            )
                          );
                        }}
                        className="p-2.5 rounded-full"
                        style={{
                          color: scheduled ? p.primary : p.textSecondary,
                        }}
                        aria-label={`Schedule ${name}`}
                      >
                        {scheduled ? (
                          <AlarmClockOff className="w-4 h-4" />
                        ) : (
                          <AlarmClock className="w-4 h-4" />
                        )}
                      </button>
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          if (scheduled) {
                            triggerSnack(s.syncStarted.replace('{name}', name));
                          }
                        }}
                        disabled={!scheduled}
                        className="p-2.5 rounded-full disabled:opacity-35"
                        style={{ color: p.text }}
                        aria-label={`Sync ${name}`}
                      >
                        <RefreshCw className="w-4 h-4" />
                      </button>
                    </div>
                  );
                })}
              </Hotspot>
            )}
          </>
        )}
      </div>
    </div>
  );

  const renderHomeGithub = () => (
    <div className="flex flex-col h-full">
      <div
        className="grid grid-cols-2 border-b"
        style={{ borderColor: p.outline, backgroundColor: p.surface }}
      >
        <button
          type="button"
          onClick={() => onSelectFeature('home-drive')}
          className="flex flex-col items-center justify-center py-2.5 gap-1 border-b-2 border-transparent text-xs font-medium"
          style={{ color: p.textSecondary }}
        >
          <GoogleDriveIcon color={p.driveAccent} size={18} />
          <span>{s.tabDrive}</span>
        </button>
        <button
          type="button"
          onClick={() => onSelectFeature('home-github')}
          className="flex flex-col items-center justify-center py-2.5 gap-1 border-b-2 text-xs font-medium"
          style={{ borderColor: p.githubAccent, color: p.text }}
        >
          <GitHubIcon color={p.githubAccent} size={18} />
          <span>{s.tabGithub}</span>
        </button>
      </div>

      <div className="flex-1 overflow-y-auto studio-scroll p-4 space-y-2.5">
        {sim.isOffline && (
          <div className="text-[13px]" style={{ color: p.text }}>
            {s.offline}
          </div>
        )}

        <Hotspot
          subId="github-add-btn"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
        >
          <button
            type="button"
            onClick={() => onSelectFeature('pat-dialog')}
            className="px-5 h-10 rounded-full text-sm font-medium"
            style={{ backgroundColor: p.primary, color: p.onPrimary }}
          >
            {s.addGithubAccount}
          </button>
        </Hotspot>

        <Hotspot
          subId="github-account-row"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
        >
          <div
            onClick={() => setGithubExpanded((v) => !v)}
            className="flex items-center min-h-[64px] px-3 rounded-xl border"
            style={{ borderColor: p.outline, backgroundColor: p.surface }}
          >
            <div className="flex-1 min-w-0 pr-2">
              <div className="text-sm font-medium truncate" style={{ color: p.text }}>
                chucklebytes482
              </div>
              <div className="text-xs truncate" style={{ color: p.textSecondary }}>
                GitHub Fine-grained PAT
              </div>
            </div>
            <div className="px-1" style={{ color: p.textSecondary }}>
              {githubExpanded ? (
                <ChevronUp className="w-4 h-4" />
              ) : (
                <ChevronDown className="w-4 h-4" />
              )}
            </div>
            <button
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                triggerSnack('Reloaded repositories');
              }}
              className="p-2 rounded-full"
              style={{ color: p.textSecondary }}
              aria-label="Reload repos"
            >
              <RefreshCw className="w-4 h-4" />
            </button>
            <button
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                onSelectFeature('delete-disconnect-dialogs');
                setSim((prev) => ({ ...prev, dialogVariant: 'disconnect' }));
              }}
              className="p-2 rounded-full"
              style={{ color: p.textSecondary }}
              aria-label="Disconnect GitHub"
            >
              <Link2Off className="w-4 h-4" />
            </button>
          </div>
        </Hotspot>

        {githubExpanded && (
          <Hotspot
            subId="github-repo-row"
            selectedSubId={selectedSubId}
            showHotspots={showHotspots}
            onSelect={onSelectSub}
            accent={p.primary}
            className="space-y-2"
          >
            {[
              { name: 'chucklebytes482/RuneeSync', branch: 'main', archived: false },
              { name: 'chucklebytes482/runee_fun', branch: 'main', archived: false },
              { name: 'chucklebytes482/notes-2025', branch: 'main', archived: true },
            ].map((repo) => (
              <div
                key={repo.name}
                onClick={() => onSelectFeature('browser-github')}
                className="flex items-center min-h-[64px] px-3 rounded-xl border"
                style={{ borderColor: p.outline, backgroundColor: p.surface }}
              >
                <div className="flex-1 min-w-0 pr-2">
                  <div className="text-sm font-medium truncate" style={{ color: p.text }}>
                    {repo.name}
                  </div>
                  <div className="text-xs truncate" style={{ color: p.textSecondary }}>
                    {repo.archived
                      ? s.archivedBranch.replace('{branch}', repo.branch)
                      : repo.branch}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    triggerSnack(s.pathCopied);
                  }}
                  className="p-2 rounded-full"
                  style={{ color: p.textSecondary }}
                  aria-label="Copy repo URL"
                >
                  <Copy className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    triggerSnack(`${repo.name}.zip`);
                  }}
                  className="p-2 rounded-full"
                  style={{ color: p.textSecondary }}
                  aria-label="Download ZIP"
                >
                  <Download className="w-4 h-4" />
                </button>
              </div>
            ))}
          </Hotspot>
        )}
      </div>
    </div>
  );

  const renderBrowser = (mode: 'drive' | 'github') => {
    const isGithub = mode === 'github';
    const selecting = isGithub && sim.githubSelectionMode;
    const entries = isGithub
      ? [
          { ref: 'docs', name: 'docs', kind: 'folder', time: '14 Dec 2026 09:20' },
          { ref: 'README.md', name: 'README.md', kind: 'file', time: '14 Dec 2026 09:18' },
          { ref: 'docs/panduan.id.md', name: 'panduan.id.md', kind: 'file', time: '13 Dec 2026 21:05' },
          { ref: 'notes.txt', name: 'notes.txt', kind: 'plain', time: '13 Dec 2026 18:10' },
          { ref: 'brand-icon.svg', name: 'brand-icon.svg', kind: 'svg', time: '12 Dec 2026 17:40' },
          { ref: 'preview-shot.png', name: 'preview-shot.png', kind: 'image', time: '12 Dec 2026 17:38' },
        ]
      : [
          { ref: 'folder-notes', name: 'Notes', kind: 'folder', downloadable: false },
          { ref: 'folder-receipts', name: 'Receipts', kind: 'folder', downloadable: false },
          { ref: 'file-backup', name: 'backup-2026.zip', kind: 'file', downloadable: true },
          { ref: 'link-spec', name: 'Project Spec', kind: 'link', downloadable: false },
        ];

    const filtered = entries.filter((item) =>
      item.name.toLowerCase().includes(browserSearch.toLowerCase())
    );

    return (
      <div className="flex flex-col h-full relative">
        {/* Top Bar */}
        <Hotspot
          subId={isGithub ? 'github-path-bar' : 'drive-top-bar'}
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
        >
          {selecting ? (
            <div className="flex items-center h-12 px-1">
              <button
                type="button"
                onClick={() => onSelectFeature('browser-github')}
                className="p-2.5 rounded-full"
                style={{ color: p.text }}
              >
                <X className="w-5 h-5" />
              </button>
              <div className="flex-1 text-lg font-normal truncate px-1" style={{ color: p.text }}>
                {s.selectedCount.replace('{n}', String(selectedRefs.length))}
              </div>
            </div>
          ) : (
            <div className="flex items-center h-12 px-1">
              <button
                type="button"
                onClick={() =>
                  onSelectFeature(isGithub ? 'home-github' : 'home-drive')
                }
                className="p-2 rounded-full"
                style={{ color: p.text }}
              >
                <ArrowLeft className="w-5 h-5" />
              </button>
              <div className="flex-1 text-lg font-normal truncate px-1" style={{ color: p.text }}>
                {isGithub ? 'RuneeSync' : 'Google Drive'}
              </div>
              <button
                type="button"
                onClick={() => triggerSnack('Refreshed')}
                className="p-2 rounded-full"
                style={{ color: p.text }}
              >
                <RefreshCw className="w-4 h-4" />
              </button>
              <button
                type="button"
                onClick={() =>
                  onSelectFeature(isGithub ? 'home-github' : 'home-drive')
                }
                className="p-2 rounded-full"
                style={{ color: p.text }}
              >
                <Home className="w-4 h-4" />
              </button>
              <button
                type="button"
                onClick={() => {
                  onSelectFeature('folder-file-dialogs');
                  setSim((prev) => ({ ...prev, dialogVariant: 'create' }));
                }}
                className="p-2 rounded-full"
                style={{ color: p.text }}
              >
                <FolderPlus className="w-4 h-4" />
              </button>
              <div className="relative">
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    setSim((prev) => ({
                      ...prev,
                      showUploadMenu: !prev.showUploadMenu,
                    }));
                  }}
                  className="p-2 rounded-full"
                  style={{ color: p.text }}
                >
                  <Upload className="w-4 h-4" />
                </button>
                {sim.showUploadMenu && (
                  <div
                    className="absolute right-0 top-10 z-20 w-40 rounded-lg border shadow-md py-1"
                    style={{ backgroundColor: p.surface, borderColor: p.outline }}
                  >
                    <button
                      type="button"
                      onClick={() => {
                        setSim((prev) => ({ ...prev, showUploadMenu: false }));
                        triggerSnack(s.uploadFile);
                      }}
                      className="w-full text-left px-3 py-2 text-xs hover:opacity-80"
                      style={{ color: p.text }}
                    >
                      {s.uploadFile}
                    </button>
                    {isGithub ? (
                      <button
                        type="button"
                        onClick={() => {
                          setSim((prev) => ({ ...prev, showUploadMenu: false }));
                          triggerSnack(s.uploadZip);
                        }}
                        className="w-full text-left px-3 py-2 text-xs hover:opacity-80"
                        style={{ color: p.text }}
                      >
                        {s.uploadZip}
                      </button>
                    ) : (
                      <button
                        type="button"
                        onClick={() => {
                          setSim((prev) => ({ ...prev, showUploadMenu: false }));
                          onSelectFeature('folder-upload-dialog');
                        }}
                        className="w-full text-left px-3 py-2 text-xs hover:opacity-80"
                        style={{ color: p.text }}
                      >
                        {s.uploadFolder}
                      </button>
                    )}
                  </div>
                )}
              </div>
            </div>
          )}

          {/* Path breadcrumb */}
          <div className="flex items-center px-4 pb-1">
            <div
              className="flex-1 font-mono text-[11px] truncate"
              style={{ color: p.textSecondary }}
            >
              {isGithub ? 'chucklebytes482/RuneeSync' : 'Google Drive / Documents'}
            </div>
            {isGithub && (
              <button
                type="button"
                onClick={() => triggerSnack(s.pathCopied)}
                className="p-1.5 rounded-full"
                style={{ color: p.textSecondary }}
              >
                <Copy className="w-3.5 h-3.5" />
              </button>
            )}
          </div>
        </Hotspot>

        {/* Entries List */}
        <div className="flex-1 overflow-y-auto studio-scroll p-4 space-y-2">
          <Hotspot
            subId="drive-search-bar"
            selectedSubId={selectedSubId}
            showHotspots={showHotspots}
            onSelect={onSelectSub}
            accent={p.primary}
          >
            <div
              className="flex items-center h-11 px-3 rounded-2xl border gap-2"
              style={{ backgroundColor: p.surface, borderColor: p.outline }}
            >
              <Search className="w-4 h-4 shrink-0" style={{ color: p.textSecondary }} />
              <input
                type="text"
                value={browserSearch}
                onChange={(e) => setBrowserSearch(e.target.value)}
                placeholder={s.searchFolder}
                className="flex-1 bg-transparent text-xs focus:outline-none"
                style={{ color: p.text }}
              />
              {browserSearch && (
                <button
                  type="button"
                  onClick={() => setBrowserSearch('')}
                  style={{ color: p.textSecondary }}
                >
                  <X className="w-4 h-4" />
                </button>
              )}
            </div>
          </Hotspot>

          <Hotspot
            subId={isGithub ? 'github-entry-row' : 'drive-entry-row'}
            selectedSubId={selectedSubId}
            showHotspots={showHotspots}
            onSelect={onSelectSub}
            accent={p.primary}
            className="space-y-2"
          >
            {filtered.length === 0 ? (
              <div className="text-xs py-4" style={{ color: p.textSecondary }}>
                {s.noResults}
              </div>
            ) : (
              filtered.map((item) => {
                const chosen = selecting && selectedRefs.includes(item.ref);
                return (
                  <div
                    key={item.ref}
                    onPointerDown={() => {
                      if (!isGithub || selecting) return;
                      clearLongPress();
                      longPressTimerRef.current = window.setTimeout(() => {
                        skipNextClickRef.current = true;
                        setSelectedRefs([item.ref]);
                        onSelectFeature('browser-github-selection');
                      }, 420);
                    }}
                    onPointerUp={clearLongPress}
                    onPointerLeave={clearLongPress}
                    onPointerCancel={clearLongPress}
                    onContextMenu={(e) => {
                      if (!isGithub || selecting) return;
                      e.preventDefault();
                      clearLongPress();
                      setSelectedRefs([item.ref]);
                      onSelectFeature('browser-github-selection');
                    }}
                    onClick={() => {
                      if (skipNextClickRef.current) {
                        skipNextClickRef.current = false;
                        return;
                      }
                      if (selecting) {
                        setSelectedRefs((prev) =>
                          prev.includes(item.ref)
                            ? prev.filter((r) => r !== item.ref)
                            : [...prev, item.ref]
                        );
                        return;
                      }
                      if (isGithub && item.kind === 'svg') {
                        onSelectFeature('image-preview-svg');
                      } else if (isGithub && item.kind === 'image') {
                        onSelectFeature('image-preview');
                      } else if (isGithub && item.kind === 'plain') {
                        onSelectFeature('text-viewer');
                      } else if (isGithub && item.kind === 'file') {
                        onSelectFeature('markdown-editor');
                      }
                    }}
                    className="flex items-center min-h-[60px] px-2 rounded-xl border transition-colors"
                    style={{
                      borderColor: p.outline,
                      backgroundColor: chosen ? p.secondaryContainer : p.surface,
                    }}
                  >
                    <div className="flex items-center gap-3 flex-1 min-w-0 px-2">
                      {item.kind === 'folder' ? (
                        <Folder className="w-5 h-5 shrink-0" style={{ color: p.primary }} />
                      ) : item.kind === 'link' ? (
                        <Link2 className="w-5 h-5 shrink-0" style={{ color: p.primary }} />
                      ) : (
                        <FileText className="w-5 h-5 shrink-0" style={{ color: p.primary }} />
                      )}
                      <div className="flex-1 min-w-0">
                        <div className="text-sm truncate" style={{ color: p.text }}>
                          {item.name}
                        </div>
                        {'time' in item && item.time && (
                          <div
                            className="font-mono text-[10px] truncate"
                            style={{ color: p.textSecondary }}
                          >
                            {item.time}
                          </div>
                        )}
                      </div>
                    </div>

                    {isGithub && (
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          triggerSnack(s.pathCopied);
                        }}
                        className="p-2 rounded-full"
                        style={{ color: p.textSecondary }}
                      >
                        <Copy className="w-4 h-4" />
                      </button>
                    )}

                    {(isGithub || ('downloadable' in item && item.downloadable)) && (
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          triggerSnack(`Downloading ${item.name}`);
                        }}
                        className="p-2 rounded-full"
                        style={{ color: p.textSecondary }}
                      >
                        <Download className="w-4 h-4" />
                      </button>
                    )}

                    {!isGithub && (
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          onSelectFeature('delete-disconnect-dialogs');
                          setSim((prev) => ({ ...prev, dialogVariant: 'delete' }));
                        }}
                        className="p-2 rounded-full"
                        style={{ color: p.error }}
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    )}
                  </div>
                );
              })
            )}
          </Hotspot>
        </div>

        {/* Bottom Selection Bar */}
        {selecting && (
          <Hotspot
            subId="github-selection-bar"
            selectedSubId={selectedSubId}
            showHotspots={showHotspots}
            onSelect={onSelectSub}
            accent={p.primary}
          >
            <div
              className="flex items-center justify-evenly h-12 border-t"
              style={{ backgroundColor: p.surfaceVariant, borderColor: p.outline }}
            >
              {selectedRefs.length === 1 && (
                <button
                  type="button"
                  onClick={() => {
                    onSelectFeature('folder-file-dialogs');
                    setSim((prev) => ({ ...prev, dialogVariant: 'rename' }));
                  }}
                  className="p-2.5 rounded-full"
                  style={{ color: p.text }}
                  aria-label="Rename"
                >
                  <Pencil className="w-4 h-4" />
                </button>
              )}
              <button
                type="button"
                onClick={() => onSelectFeature('move-picker-dialog')}
                className="p-2.5 rounded-full"
                style={{ color: p.text }}
                aria-label="Move"
              >
                <FolderInput className="w-4 h-4" />
              </button>
              <button
                type="button"
                onClick={() => {
                  onSelectFeature('delete-disconnect-dialogs');
                  setSim((prev) => ({ ...prev, dialogVariant: 'delete' }));
                }}
                className="p-2.5 rounded-full"
                style={{ color: p.error }}
                aria-label="Delete selected"
              >
                <Trash2 className="w-4 h-4" />
              </button>
            </div>
          </Hotspot>
        )}
      </div>
    );
  };

  const renderMarkdownEditor = () => {
    const isEditing = sim.mdMode === 'edit' || sim.mdMode === 'saving' || sim.mdMode === 'discard';
    return (
      <div className="flex flex-col h-full relative">
        <Hotspot
          subId="md-top-bar"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
        >
          <div className="flex items-center h-12 px-1 border-b" style={{ borderColor: p.outline }}>
            <button
              type="button"
              onClick={() => onSelectFeature('browser-github')}
              className="p-2 rounded-full"
              style={{ color: p.text }}
            >
              <ArrowLeft className="w-5 h-5" />
            </button>
            <div className="flex-1 text-lg font-normal truncate px-1" style={{ color: p.text }}>
              {sim.mdMode === 'plain' ? 'notes.txt' : 'panduan.id.md'}
            </div>
            {!isEditing && sim.mdMode !== 'plain' && (
              <button
                type="button"
                onClick={() => setSim((prev) => ({ ...prev, mdMode: 'edit' }))}
                className="p-2.5 rounded-full"
                style={{ color: p.text }}
              >
                <Pencil className="w-4 h-4" />
              </button>
            )}
          </div>
          {sim.mdMode === 'saving' && (
            <div className="h-1 w-full overflow-hidden" style={{ backgroundColor: p.surfaceVariant }}>
              <div className="h-full w-2/3 animate-pulse" style={{ backgroundColor: p.primary }} />
            </div>
          )}
        </Hotspot>

        {isEditing ? (
          <Hotspot
            subId="md-editor-area"
            selectedSubId={selectedSubId}
            showHotspots={showHotspots}
            onSelect={onSelectSub}
            accent={p.primary}
            className="flex-1 flex flex-col p-3 gap-2"
          >
            <textarea
              value={mdDraft}
              onChange={(e) => setMdDraft(e.target.value)}
              disabled={sim.mdMode === 'saving'}
              className="flex-1 w-full p-3 rounded-lg border font-mono text-xs leading-relaxed resize-none focus:outline-none"
              style={{
                backgroundColor: p.surface,
                borderColor: p.primary,
                color: p.text,
              }}
            />
            <div className="flex items-center justify-end gap-2 pt-1">
              <button
                type="button"
                onClick={() => setSim((prev) => ({ ...prev, mdMode: 'discard' }))}
                className="h-10 px-4 text-sm font-medium rounded-full"
                style={{ color: p.primary }}
              >
                {s.actionCancel}
              </button>
              <button
                type="button"
                disabled={sim.mdMode === 'saving'}
                onClick={() => {
                  setSim((prev) => ({ ...prev, mdMode: 'saving' }));
                  window.setTimeout(() => {
                    setSim((prev) => ({ ...prev, mdMode: 'read' }));
                    triggerSnack('Committed to main');
                  }, 850);
                }}
                className="h-10 px-5 text-sm font-medium rounded-full disabled:opacity-45"
                style={{ backgroundColor: p.primary, color: p.onPrimary }}
              >
                {s.done}
              </button>
            </div>
          </Hotspot>
        ) : (
          <Hotspot
            subId="md-reader"
            selectedSubId={selectedSubId}
            showHotspots={showHotspots}
            onSelect={onSelectSub}
            accent={p.primary}
            className="flex-1 overflow-y-auto studio-scroll p-4"
          >
            {sim.mdMode === 'plain' ? (
              <pre
                className="font-mono text-xs leading-relaxed whitespace-pre-wrap"
                style={{ color: p.text }}
              >
                {mdDraft}
              </pre>
            ) : (
              <div className="space-y-3 text-sm" style={{ color: p.text }}>
                <div
                  className="p-2.5 rounded-lg text-xs space-y-1"
                  style={{ backgroundColor: p.surfaceVariant }}
                >
                  <div className="flex gap-2">
                    <span className="font-bold w-16">nama</span>
                    <span>RuneeSync</span>
                  </div>
                  <div className="flex gap-2">
                    <span className="font-bold w-16">urutan</span>
                    <span>1</span>
                  </div>
                </div>
                <h1 className="text-xl font-semibold">RuneeSync</h1>
                <p className="text-[13px] leading-relaxed">
                  Sinkron folder perangkat dengan GitHub dan Google Drive.
                </p>
                <div className="space-y-1.5 text-[13px]">
                  <label className="flex items-center gap-2">
                    <input type="checkbox" checked readOnly />
                    <span>Auto sync berkala</span>
                  </label>
                  <label className="flex items-center gap-2">
                    <input type="checkbox" checked={false} readOnly />
                    <span>Tambah folder baru</span>
                  </label>
                </div>
                <div className="relative rounded-lg" style={{ backgroundColor: p.surfaceVariant }}>
                  <pre className="font-mono text-[11px] leading-relaxed p-3 pr-11 overflow-x-auto no-scrollbar" style={{ color: p.text }}>
                    <code>git pull --ff-only origin main</code>
                  </pre>
                  <button
                    type="button"
                    aria-label={lang === 'id' ? 'Salin blok kode' : 'Copy code block'}
                    onClick={async (e) => {
                      e.stopPropagation();
                      const ok = await copyToClipboard('git pull --ff-only origin main');
                      if (ok) {
                        setCodeCopied(true);
                        window.setTimeout(() => setCodeCopied(false), 2000);
                      }
                    }}
                    className="absolute top-1.5 right-1.5 w-7 h-7 rounded flex items-center justify-center border transition-colors"
                    style={{
                      backgroundColor: p.surface,
                      borderColor: `${p.outline}99`,
                      color: codeCopied ? p.githubAccent : p.textSecondary,
                    }}
                  >
                    {codeCopied ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
                  </button>
                </div>
                <div className="flex items-start gap-2.5 pt-1">
                  <div
                    className="w-1 self-stretch rounded"
                    style={{ backgroundColor: p.primary }}
                  />
                  <p className="text-xs italic" style={{ color: p.textSecondary }}>
                    Perubahan dikirim sebagai satu commit atomik.
                  </p>
                </div>
              </div>
            )}
          </Hotspot>
        )}

        {sim.mdMode === 'discard' && (
          <div className="absolute inset-0 bg-black/50 flex items-center justify-center p-5 z-30">
            <div
              className="w-full rounded-[28px] p-6 space-y-4 shadow-xl"
              style={{ backgroundColor: p.surface, color: p.text }}
            >
              <div className="text-lg font-medium">{s.discardTitle}</div>
              <div className="text-xs leading-relaxed" style={{ color: p.textSecondary }}>
                {s.discardBody}
              </div>
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setSim((prev) => ({ ...prev, mdMode: 'edit' }))}
                  className="px-3 py-2 text-xs font-medium"
                  style={{ color: p.primary }}
                >
                  {s.continueEdit}
                </button>
                <button
                  type="button"
                  onClick={() => setSim((prev) => ({ ...prev, mdMode: 'read' }))}
                  className="px-3 py-2 text-xs font-medium"
                  style={{ color: p.error }}
                >
                  {s.discardAction}
                </button>
              </div>
            </div>
          </div>
        )}
      </div>
    );
  };

  const renderImagePreview = () => (
    <div className="flex flex-col h-full">
      <Hotspot
        subId="img-top-bar"
        selectedSubId={selectedSubId}
        showHotspots={showHotspots}
        onSelect={onSelectSub}
        accent={p.primary}
      >
        <div className="flex items-center h-12 px-1 border-b" style={{ borderColor: p.outline }}>
          <button
            type="button"
            onClick={() => onSelectFeature('browser-github')}
            className="p-2 rounded-full"
            style={{ color: p.text }}
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <div className="flex-1 text-lg font-normal truncate px-1" style={{ color: p.text }}>
            {sim.imgMode === 'svg' ? 'ic_launcher.svg' : 'preview-shot.png'}
          </div>
          <button
            type="button"
            onClick={() => triggerSnack('Saved to Downloads')}
            className="p-2.5 rounded-full"
            style={{ color: p.text }}
          >
            <Download className="w-4 h-4" />
          </button>
        </div>
      </Hotspot>

      <Hotspot
        subId="img-canvas"
        selectedSubId={selectedSubId}
        showHotspots={showHotspots}
        onSelect={onSelectSub}
        accent={p.primary}
        className="flex-1 flex flex-col items-center justify-center p-4 overflow-hidden"
      >
        {sim.imgMode === 'loading' ? (
          <div
            onClick={(e) => {
              e.stopPropagation();
              onSelectSub('img-canvas');
              setSim((prev) => ({ ...prev, imgMode: 'error' }));
            }}
            className="flex flex-col items-center gap-3 cursor-pointer p-4"
          >
            <div
              className="w-8 h-8 rounded-full border-2 border-t-transparent animate-spin"
              style={{ borderColor: `${p.primary} transparent ${p.primary} ${p.primary}` }}
            />
            <span className="text-[11px]" style={{ color: p.textSecondary }}>
              {s.loading}
            </span>
          </div>
        ) : sim.imgMode === 'error' ? (
          <div
            onClick={(e) => {
              e.stopPropagation();
              onSelectSub('img-canvas');
              setSim((prev) => ({ ...prev, imgMode: 'loading' }));
            }}
            className="text-xs text-center px-4 py-6 space-y-2 cursor-pointer"
          >
            <div style={{ color: p.error }}>
              {lang === 'id'
                ? 'Berkas terlalu besar untuk dipratinjau. Unduh untuk melihatnya.'
                : 'File is too large to preview. Download it to view.'}
            </div>
            <div className="text-[11px]" style={{ color: p.textSecondary }}>
              {lang === 'id' ? 'Ketuk area ini untuk simulasi memuat ulang' : 'Tap canvas to simulate loading'}
            </div>
          </div>
        ) : (
          <div className="flex flex-col items-center gap-3 w-full">
            <div
              className="w-36 h-36 rounded-2xl border flex items-center justify-center overflow-hidden transition-transform"
              style={{
                borderColor: p.outline,
                backgroundColor: p.surfaceVariant,
                transform: `scale(${imgZoom})`,
              }}
            >
              {sim.imgMode === 'svg' ? (
                <svg viewBox="0 0 108 108" className="w-28 h-28">
                  <circle cx="54" cy="54" r="42" fill="#4285F4" />
                  <path
                    d="M54 32v8a14 14 0 0 1 11.5 22l4.4 4.4A20 20 0 0 0 54 32zm0 44v-8a14 14 0 0 1-11.5-22l-4.4-4.4A20 20 0 0 0 54 76z"
                    fill="#FFFFFF"
                  />
                </svg>
              ) : (
                <div className="text-center space-y-2 p-4">
                  <div
                    className="w-14 h-14 mx-auto rounded-full flex items-center justify-center"
                    style={{ backgroundColor: p.primary, color: p.onPrimary }}
                  >
                    <RefreshCw className="w-7 h-7" />
                  </div>
                  <div className="text-xs font-medium" style={{ color: p.text }}>
                    RuneeSync · 1080×1920
                  </div>
                </div>
              )}
            </div>
            {sim.imgMode === 'raster' && (
              <div className="flex items-center gap-2 z-10">
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    setImgZoom((z) => Math.max(1, +(z - 0.25).toFixed(2)));
                  }}
                  className="p-2 rounded-full border"
                  style={{ borderColor: p.outline, color: p.text, backgroundColor: p.surface }}
                >
                  <ZoomOut className="w-4 h-4" />
                </button>
                <span className="font-mono text-xs tabular-nums" style={{ color: p.textSecondary }}>
                  {imgZoom.toFixed(2)}x
                </span>
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    setImgZoom((z) => Math.min(2, +(z + 0.25).toFixed(2)));
                  }}
                  className="p-2 rounded-full border"
                  style={{ borderColor: p.outline, color: p.text, backgroundColor: p.surface }}
                >
                  <ZoomIn className="w-4 h-4" />
                </button>
              </div>
            )}
          </div>
        )}
      </Hotspot>
    </div>
  );

  const renderModalWrapper = (children: React.ReactNode) => (
    <div className="relative h-full">
      <div className="opacity-35 pointer-events-none h-full overflow-hidden">
        {renderHomeGithub()}
      </div>
      <div className="absolute inset-0 bg-black/50 flex items-center justify-center p-3 z-20 overflow-y-auto studio-scroll">
        <div
          className="w-full max-w-[340px] max-h-full overflow-y-auto studio-scroll rounded-[24px] p-4 space-y-3 shadow-xl my-auto"
          style={{ backgroundColor: p.surface, color: p.text }}
        >
          {children}
        </div>
      </div>
    </div>
  );

  const renderPatDialog = () =>
    renderModalWrapper(
      <>
        <div className="text-lg font-medium">{s.addGithubAccount}</div>
        {sim.patChecking && (
          <div className="h-1 w-full overflow-hidden rounded" style={{ backgroundColor: p.surfaceVariant }}>
            <div className="h-full w-2/3 animate-pulse" style={{ backgroundColor: p.primary }} />
          </div>
        )}
        <Hotspot
          subId="pat-input"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
          className="space-y-2.5"
        >
          <div className="text-xs leading-relaxed" style={{ color: p.textSecondary }}>
            {s.patHelp}
          </div>
          <div>
            <div className="text-[11px] mb-1" style={{ color: p.textSecondary }}>
              {s.patLabel}
            </div>
            <input
              type="password"
              value={patValue}
              onChange={(e) => {
                setPatValue(e.target.value);
                if (sim.patError) {
                  setSim((prev) => ({ ...prev, patError: false }));
                }
              }}
              disabled={sim.patChecking}
              className="w-full h-10 px-3 rounded-lg border text-xs font-mono focus:outline-none"
              style={{
                borderColor: sim.patError ? p.error : p.outline,
                backgroundColor: p.surface,
                color: p.text,
              }}
            />
          </div>
          {sim.patError && (
            <div className="text-xs" style={{ color: p.error }}>
              {lang === 'id'
                ? 'Gagal memverifikasi PAT GitHub.'
                : 'Could not verify the GitHub PAT.'}
            </div>
          )}
        </Hotspot>
        <Hotspot
          subId="pat-actions"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
          className="flex justify-end gap-2"
        >
          <button
            type="button"
            disabled={sim.patChecking}
            onClick={() => onSelectFeature('home-github')}
            className="px-3 py-2 text-xs font-medium disabled:opacity-40"
            style={{ color: p.primary }}
          >
            {s.actionCancel}
          </button>
          <button
            type="button"
            disabled={!patValue.trim() || sim.patChecking}
            onClick={() => {
              const willFail = sim.patError || patValue.trim().toLowerCase().includes('invalid');
              setSim((prev) => ({ ...prev, patChecking: true, patError: false }));
              window.setTimeout(() => {
                setSim((prev) => ({
                  ...prev,
                  patChecking: false,
                  patError: willFail,
                }));
                if (!willFail) {
                  triggerSnack('Connected @chucklebytes482');
                }
              }, 850);
            }}
            className="px-3 py-2 text-xs font-medium disabled:opacity-40"
            style={{ color: p.primary }}
          >
            {sim.patChecking ? s.checking : s.connectAction}
          </button>
        </Hotspot>
      </>
    );

  const renderFolderUploadDialog = () =>
    renderModalWrapper(
      <>
        <div className="text-lg font-medium">{s.uploadTitle}</div>
        <Hotspot
          subId="upload-queue-list"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
          className="space-y-2"
        >
          <div className="text-xs" style={{ color: p.textSecondary }}>
            {queuedFolders.length === 0
              ? s.noFolderSelected
              : s.foldersSelected.replace('{n}', String(queuedFolders.length))}
          </div>
          <div className="max-h-32 overflow-y-auto space-y-1">
            {queuedFolders.map((folder) => (
              <div key={folder} className="flex items-center text-xs py-1">
                <span className="flex-1 truncate">{folder}</span>
                <button
                  type="button"
                  onClick={() =>
                    setQueuedFolders((prev) => prev.filter((f) => f !== folder))
                  }
                  className="p-1"
                  style={{ color: p.textSecondary }}
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              </div>
            ))}
          </div>
          <button
            type="button"
            onClick={() =>
              setQueuedFolders((prev) => [
                ...prev,
                `Documents/Folder_${prev.length + 1}`,
              ])
            }
            className="text-xs font-medium py-1"
            style={{ color: p.primary }}
          >
            {s.addFolder}
          </button>
        </Hotspot>

        <Hotspot
          subId="upload-mirror-box"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
          className="space-y-2"
        >
          <label className="flex items-center gap-2.5 text-xs cursor-pointer">
            <input
              type="checkbox"
              checked={mirrorChecked}
              onChange={(e) => setMirrorChecked(e.target.checked)}
            />
            <span>{s.mirrorLabel}</span>
          </label>
          {mirrorChecked && (
            <div className="text-[11px] leading-relaxed" style={{ color: p.textSecondary }}>
              {s.mirrorDesc}
            </div>
          )}
          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => onSelectFeature('browser-drive')}
              className="px-3 py-2 text-xs font-medium"
              style={{ color: p.primary }}
            >
              {s.actionCancel}
            </button>
            <button
              type="button"
              disabled={queuedFolders.length === 0}
              onClick={() => triggerSnack(mirrorChecked ? s.mirrorAction : s.uploadAction)}
              className="px-3 py-2 text-xs font-medium disabled:opacity-40"
              style={{ color: p.primary }}
            >
              {mirrorChecked ? s.mirrorAction : s.uploadAction}
            </button>
          </div>
        </Hotspot>
      </>
    );

  const renderMovePickerDialog = () =>
    renderModalWrapper(
      <>
        <div className="text-lg font-medium">{s.moveTitle}</div>
        <Hotspot
          subId="move-breadcrumb"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
          className="space-y-1.5"
        >
          <div className="font-mono text-[11px]" style={{ color: p.textSecondary }}>
            {moveFolderDepth === 'root'
              ? 'chucklebytes482/RuneeSync'
              : 'chucklebytes482/RuneeSync / docs'}
          </div>
          {moveFolderDepth === 'docs' && (
            <button
              type="button"
              onClick={() => setMoveFolderDepth('root')}
              className="inline-flex items-center gap-1.5 text-xs font-medium py-1"
              style={{ color: p.primary }}
            >
              <ArrowUp className="w-3.5 h-3.5" />
              <span>{s.moveUp}</span>
            </button>
          )}
        </Hotspot>

        <Hotspot
          subId="move-folder-list"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
          className="space-y-2"
        >
          {moveFolderDepth === 'docs' && (
            <div className="text-xs" style={{ color: p.error }}>
              {lang === 'id'
                ? 'Pilih folder lain sebagai tujuan.'
                : 'Choose a different folder.'}
            </div>
          )}
          <div className="space-y-1">
            {(moveFolderDepth === 'root' ? ['docs', 'scripts', 'app'] : []).map(
              (f) => (
                <button
                  key={f}
                  type="button"
                  onClick={() => {
                    if (f === 'docs') setMoveFolderDepth('docs');
                    else triggerSnack(`Selected /${f}`);
                  }}
                  className="w-full flex items-center gap-3 h-11 px-2 rounded-lg hover:opacity-80 text-xs"
                >
                  <Folder className="w-4 h-4" style={{ color: p.primary }} />
                  <span>{f}</span>
                </button>
              )
            )}
            {moveFolderDepth === 'docs' && (
              <div className="text-xs py-2" style={{ color: p.textSecondary }}>
                {s.noSubfolders}
              </div>
            )}
          </div>
          <div className="flex justify-end gap-2 pt-1">
            <button
              type="button"
              onClick={() => onSelectFeature('browser-github')}
              className="px-3 py-2 text-xs font-medium"
              style={{ color: p.primary }}
            >
              {s.actionCancel}
            </button>
            <button
              type="button"
              disabled={moveFolderDepth === 'docs'}
              onClick={() => triggerSnack('Moved 1 item')}
              className="px-3 py-2 text-xs font-medium disabled:opacity-40"
              style={{ color: p.primary }}
            >
              {s.moveHere}
            </button>
          </div>
        </Hotspot>
      </>
    );

  const renderBrowserDialogs = () =>
    renderModalWrapper(
      sim.dialogVariant === 'create' ? (
        <Hotspot
          subId="dlg-new-folder"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
          className="space-y-4"
        >
          <div className="text-lg font-medium">{s.createFolderTitle}</div>
          <div>
            <div className="text-[11px] mb-1" style={{ color: p.textSecondary }}>
              {s.folderNameLabel}
            </div>
            <input
              type="text"
              value={folderInput}
              onChange={(e) => setFolderInput(e.target.value)}
              className="w-full h-10 px-3 rounded-lg border text-xs focus:outline-none"
              style={{ borderColor: p.outline, backgroundColor: p.surface, color: p.text }}
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => onSelectFeature('browser-github')}
              className="px-3 py-2 text-xs font-medium"
              style={{ color: p.primary }}
            >
              {s.actionCancel}
            </button>
            <button
              type="button"
              onClick={() => triggerSnack(`Created ${folderInput}`)}
              className="px-3 py-2 text-xs font-medium"
              style={{ color: p.primary }}
            >
              {s.createAction}
            </button>
          </div>
        </Hotspot>
      ) : sim.dialogVariant === 'rename' ? (
        <Hotspot
          subId="dlg-rename"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
          className="space-y-4"
        >
          <div className="text-lg font-medium">{s.renameAction}</div>
          <div>
            <div className="text-[11px] mb-1" style={{ color: p.textSecondary }}>
              {s.newNameLabel}
            </div>
            <input
              type="text"
              value={renameInput}
              onChange={(e) => setRenameInput(e.target.value)}
              className="w-full h-10 px-3 rounded-lg border text-xs focus:outline-none"
              style={{ borderColor: p.outline, backgroundColor: p.surface, color: p.text }}
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => onSelectFeature('browser-github')}
              className="px-3 py-2 text-xs font-medium"
              style={{ color: p.primary }}
            >
              {s.actionCancel}
            </button>
            <button
              type="button"
              onClick={() => triggerSnack(`Renamed to ${renameInput}`)}
              className="px-3 py-2 text-xs font-medium"
              style={{ color: p.primary }}
            >
              {s.renameConfirm}
            </button>
          </div>
        </Hotspot>
      ) : (
        <Hotspot
          subId="dlg-delete"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
          className="space-y-4"
        >
          <div className="text-lg font-medium">
            {sim.dialogVariant === 'disconnect' ? s.disconnectTitle : s.deleteFolderTitle}
          </div>
          <div className="text-xs leading-relaxed" style={{ color: p.textSecondary }}>
            {sim.dialogVariant === 'disconnect'
              ? lang === 'id'
                ? 'chucklebytes482 dihapus dari repo. File remote dan hasil unduhan tidak berubah.'
                : 'chucklebytes482 was removed from repo. Remote files and downloads are unchanged.'
              : lang === 'id'
                ? 'Notes akan dipindahkan ke Sampah Google Drive. Seluruh isi folder ikut terhapus.'
                : 'Notes will be moved to Google Drive Trash. The whole folder will also be deleted.'}
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() =>
                onSelectFeature(
                  sim.dialogVariant === 'disconnect' ? 'home-github' : 'browser-github'
                )
              }
              className="px-3 py-2 text-xs font-medium"
              style={{ color: p.primary }}
            >
              {s.actionCancel}
            </button>
            <button
              type="button"
              onClick={() =>
                triggerSnack(
                  sim.dialogVariant === 'disconnect' ? s.disconnectAction : s.actionDelete
                )
              }
              className="px-3 py-2 text-xs font-medium"
              style={{
                color: sim.dialogVariant === 'disconnect' ? p.primary : p.error,
              }}
            >
              {sim.dialogVariant === 'disconnect' ? s.disconnectAction : s.actionDelete}
            </button>
          </div>
        </Hotspot>
      )
    );

  const renderSingleComponent = (kind: 'guide' | 'search') => (
    <div className="flex flex-col h-full p-4 justify-center gap-4">
      <div className="text-xs font-mono text-center" style={{ color: p.textSecondary }}>
        {kind === 'guide' ? 'GuideWebCard.kt:29' : 'CommonComponents.kt:28'}
      </div>
      {kind === 'guide' ? (
        <Hotspot
          subId="guide-surface"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
        >
          <div
            onClick={() => triggerSnack(REPO_INFO.guideUrl)}
            className="p-4 rounded-xl"
            style={{ backgroundColor: p.secondaryContainer }}
          >
            <div className="text-[15px] font-semibold" style={{ color: p.text }}>
              {s.guideTitle}
            </div>
            <div className="text-[13px] mt-1" style={{ color: p.textSecondary }}>
              {s.guideDesc}
            </div>
          </div>
        </Hotspot>
      ) : (
        <Hotspot
          subId="search-field"
          selectedSubId={selectedSubId}
          showHotspots={showHotspots}
          onSelect={onSelectSub}
          accent={p.primary}
        >
          <div
            className="flex items-center h-12 px-3 rounded-2xl border gap-2"
            style={{ backgroundColor: p.surface, borderColor: p.outline }}
          >
            <Search className="w-4 h-4 shrink-0" style={{ color: p.textSecondary }} />
            <input
              type="text"
              value={browserSearch}
              onChange={(e) => setBrowserSearch(e.target.value)}
              placeholder={s.searchFolder}
              className="flex-1 bg-transparent text-xs focus:outline-none"
              style={{ color: p.text }}
            />
            {browserSearch && (
              <button
                type="button"
                onClick={() => setBrowserSearch('')}
                style={{ color: p.textSecondary }}
              >
                <X className="w-4 h-4" />
              </button>
            )}
          </div>
        </Hotspot>
      )}
    </div>
  );

  const renderScreen = () => {
    const activeScreenId =
      FEATURES.find((f) => f.id === featureId)?.previewScreenId ?? featureId;
    switch (activeScreenId) {
      case 'home-drive':
        return renderHomeDrive();
      case 'home-github':
        return renderHomeGithub();
      case 'browser-drive':
        return renderBrowser('drive');
      case 'browser-github':
        return renderBrowser('github');
      case 'markdown-editor':
        return renderMarkdownEditor();
      case 'image-preview':
        return renderImagePreview();
      case 'pat-dialog':
        return renderPatDialog();
      case 'folder-upload-dialog':
        return renderFolderUploadDialog();
      case 'move-picker-dialog':
        return renderMovePickerDialog();
      case 'folder-file-dialogs':
        return renderBrowserDialogs();
      case 'guide-web-card':
        return renderSingleComponent('guide');
      case 'compact-search-bar':
        return renderSingleComponent('search');
      default:
        return renderHomeDrive();
    }
  };

  return (
    <div
      className="w-full max-w-[336px] h-[min(100%,540px)] min-h-[380px] rounded-[30px] p-2 my-auto shadow-xl border select-none flex flex-col shrink-0"
      style={{
        backgroundColor: theme === 'dark' ? '#0B0B0A' : '#262522',
        borderColor: theme === 'dark' ? '#363530' : '#403E39',
      }}
    >
      <div
        className="flex-1 min-h-0 rounded-[22px] overflow-hidden flex flex-col relative"
        style={{ backgroundColor: p.background, color: p.text }}
      >
        {/* Android Status Bar */}
        <div
          className="h-7 px-5 flex items-center justify-between text-[11px] font-medium shrink-0"
          style={{ backgroundColor: p.surface, color: p.text }}
        >
          <span className="tabular-nums">9:41</span>
          <div className="w-16 h-3.5 rounded-full bg-black/85" aria-hidden="true" />
          <div className="flex items-center gap-1.5">
            <Signal className="w-3 h-3" />
            <Wifi className="w-3 h-3" />
            <BatteryFull className="w-3.5 h-3.5" />
          </div>
        </div>

        {/* Active App Content */}
        <div className="flex-1 min-h-0 overflow-hidden">{renderScreen()}</div>

        {/* Snackbar feedback */}
        {snackbar && (
          <div className="absolute bottom-7 left-3 right-3 z-40">
            <div
              className="px-4 py-2.5 rounded-lg text-xs shadow-md"
              style={{
                backgroundColor: theme === 'dark' ? '#EDEBE6' : '#262522',
                color: theme === 'dark' ? '#141414' : '#FFFFFF',
              }}
            >
              {snackbar}
            </div>
          </div>
        )}

        {/* Android Gesture Navigation Pill */}
        <div
          className="h-5 flex items-center justify-center shrink-0"
          style={{ backgroundColor: p.background }}
        >
          <div
            className="w-24 h-1 rounded-full opacity-35"
            style={{ backgroundColor: p.text }}
          />
        </div>
      </div>
    </div>
  );
};
