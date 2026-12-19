/**
 * Copy text to clipboard with synchronous execCommand fallback first so
 * embedded iframes without clipboard-write Permissions-Policy still succeed
 * within the user click gesture.
 */
export async function copyToClipboard(text: string): Promise<boolean> {
  if (!text) return false;

  if (typeof window !== 'undefined') {
    const bridge = (window as unknown as { AndroidPreviewBridge?: { copyText?: (t: string) => boolean } }).AndroidPreviewBridge;
    if (bridge?.copyText) {
      try {
        if (bridge.copyText(text)) return true;
      } catch {
        // Fallback below
      }
    }
  }


  // 1. Synchronous textarea + execCommand fallback (works inside iframes)
  try {
    const textarea = document.createElement('textarea');
    textarea.value = text;
    textarea.setAttribute('readonly', '');
    textarea.style.position = 'fixed';
    textarea.style.top = '0';
    textarea.style.left = '-9999px';
    textarea.style.opacity = '0';
    document.body.appendChild(textarea);

    const selection = document.getSelection();
    const savedRanges: Range[] = [];
    if (selection) {
      for (let i = 0; i < selection.rangeCount; i += 1) {
        savedRanges.push(selection.getRangeAt(i));
      }
    }

    textarea.focus({ preventScroll: true });
    textarea.select();
    textarea.setSelectionRange(0, text.length);

    const copied = document.execCommand('copy');
    document.body.removeChild(textarea);

    if (selection) {
      selection.removeAllRanges();
      savedRanges.forEach((r) => selection.addRange(r));
    }

    if (copied) return true;
  } catch {
    // Fall through to async Clipboard API
  }

  // 2. Async Clipboard API
  try {
    if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
      await navigator.clipboard.writeText(text);
      return true;
    }
  } catch {
    return false;
  }

  return false;
}
