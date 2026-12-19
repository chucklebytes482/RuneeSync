import React, { useMemo, useState } from 'react';
import { FEATURES, PreviewLang, PreviewTheme, SimControlsState } from '../data/appCatalog';
import { GUIDE_STEPS, GUIDE_UI_STRINGS } from '../data/guideCatalog';
import { PhoneFrame } from './PhoneFrame';

interface GuideViewProps {
  theme: PreviewTheme;
  lang: PreviewLang;
}

const DEFAULT_GUIDE_SIM: SimControlsState = {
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

export const GuideView: React.FC<GuideViewProps> = ({ theme, lang }) => {
  const [activeStepId, setActiveStepId] = useState<string>(GUIDE_STEPS[0].id);
  const [phoneFeatureId, setPhoneFeatureId] = useState<string>(GUIDE_STEPS[0].featureId);
  const [sim, setSim] = useState<SimControlsState>({
    ...DEFAULT_GUIDE_SIM,
    ...GUIDE_STEPS[0].simPreset,
  });

  const activeStep = useMemo(
    () => GUIDE_STEPS.find((s) => s.id === activeStepId) ?? GUIDE_STEPS[0],
    [activeStepId]
  );

  const labels = GUIDE_UI_STRINGS[lang];
  const isDark = theme === 'dark';

  const palette = isDark
    ? {
        bg: '#202124',
        surface: '#292A2D',
        surfaceVariant: '#3C4043',
        border: '#5F6368',
        text: '#E8EAED',
        textMuted: '#9AA0A6',
        primary: '#8AB4F8',
        primarySoft: '#1E3A5F',
      }
    : {
        bg: '#FFFFFF',
        surface: '#FFFFFF',
        surfaceVariant: '#F1F3F4',
        border: '#DADCE0',
        text: '#202124',
        textMuted: '#5F6368',
        primary: '#4285F4',
        primarySoft: '#E8F0FE',
      };

  const handleSelectStep = (stepId: string) => {
    const step = GUIDE_STEPS.find((s) => s.id === stepId);
    if (!step) return;
    setActiveStepId(step.id);
    setPhoneFeatureId(step.featureId);
    setSim({
      ...DEFAULT_GUIDE_SIM,
      ...step.simPreset,
    });
  };

  const handlePhoneNavigate = (featureId: string) => {
    const spec = FEATURES.find((f) => f.id === featureId);
    setPhoneFeatureId(featureId);
    setSim(() => ({
      ...DEFAULT_GUIDE_SIM,
      ...spec?.simPreset,
    }));
    const matchingStep = GUIDE_STEPS.find((s) => s.featureId === featureId);
    if (matchingStep) {
      setActiveStepId(matchingStep.id);
    }
  };

  return (
    <div
      className="min-h-dvh w-full flex items-center justify-center p-3 sm:p-5"
      style={{
        backgroundColor: palette.bg,
        color: palette.text,
        fontFamily: 'Roboto, "Helvetica Neue", Arial, sans-serif',
      }}
    >
      <div className="w-full max-w-[780px] grid grid-cols-1 md:grid-cols-[minmax(0,1fr)_336px] gap-4 md:gap-6 items-center">
        {/* Step selector + plain non-technical copy */}
        <div className="min-w-0 space-y-3">
          {/* Compact horizontal step switcher on small screens; clean list on desktop */}
          <div className="flex md:flex-col gap-1.5 overflow-x-auto no-scrollbar pb-1 md:pb-0">
            {GUIDE_STEPS.map((step, index) => {
              const selected = step.id === activeStep.id;
              return (
                <button
                  key={step.id}
                  type="button"
                  onClick={() => handleSelectStep(step.id)}
                  className="text-left px-3 py-2 rounded-xl border transition-colors shrink-0 md:shrink flex items-center gap-2.5"
                  style={{
                    backgroundColor: selected ? palette.primarySoft : palette.surface,
                    borderColor: selected ? palette.primary : palette.border,
                    color: selected ? palette.primary : palette.text,
                  }}
                >
                  <span
                    className="w-5 h-5 rounded-full text-[11px] font-medium flex items-center justify-center shrink-0 tabular-nums"
                    style={{
                      backgroundColor: selected ? palette.primary : palette.surfaceVariant,
                      color: selected ? (isDark ? '#202124' : '#FFFFFF') : palette.textMuted,
                    }}
                  >
                    {index + 1}
                  </span>
                  <span className="text-[13px] font-medium whitespace-nowrap md:whitespace-normal">
                    {lang === 'id' ? step.titleId : step.titleEn}
                  </span>
                </button>
              );
            })}
          </div>

          {/* Active step description */}
          <div
            className="p-3.5 rounded-xl border space-y-1.5"
            style={{
              backgroundColor: palette.surfaceVariant,
              borderColor: palette.border,
            }}
          >
            <div className="text-[14px] font-medium" style={{ color: palette.text }}>
              {lang === 'id' ? activeStep.titleId : activeStep.titleEn}
            </div>
            <p className="text-[13px] leading-relaxed" style={{ color: palette.textMuted }}>
              {lang === 'id' ? activeStep.summaryId : activeStep.summaryEn}
            </p>
            <p className="text-[12px]" style={{ color: palette.primary }}>
              {lang === 'id' ? activeStep.tipId : activeStep.tipEn}
            </p>
          </div>
        </div>

        {/* Interactive Phone Frame without developer hotspots */}
        <div className="flex flex-col items-center justify-center gap-2">
          <PhoneFrame
            featureId={phoneFeatureId}
            selectedSubId={null}
            onSelectSub={() => {}}
            onSelectFeature={handlePhoneNavigate}
            theme={theme}
            lang={lang}
            showHotspots={false}
            sim={sim}
            setSim={setSim}
          />
          <div className="text-[11px]" style={{ color: palette.textMuted }}>
            {labels.interactiveHint}
          </div>
        </div>
      </div>
    </div>
  );
};
