import { PreviewLang, SimControlsState } from './appCatalog';

export interface GuideStepSpec {
  id: string;
  featureId: string;
  titleId: string;
  titleEn: string;
  summaryId: string;
  summaryEn: string;
  tipId: string;
  tipEn: string;
  simPreset?: Partial<SimControlsState>;
}

export const GUIDE_UI_STRINGS: Record<
  PreviewLang,
  {
    sectionTitle: string;
    interactiveHint: string;
    stepOf: string;
  }
> = {
  id: {
    sectionTitle: 'Panduan interaktif',
    interactiveHint: 'Ketuk langsung layar ponsel untuk mencoba.',
    stepOf: 'Langkah {n} dari {total}',
  },
  en: {
    sectionTitle: 'Interactive guide',
    interactiveHint: 'Tap directly on the phone screen to try it out.',
    stepOf: 'Step {n} of {total}',
  },
};

export const GUIDE_STEPS: GuideStepSpec[] = [
  {
    id: 'drive-home',
    featureId: 'home-drive',
    titleId: 'Sambungkan Drive & Jadwal',
    titleEn: 'Connect Drive & Schedule',
    summaryId:
      'Tautkan akun Google Drive Anda, lalu nyalakan jadwal berkala atau sinkronkan folder Documents secara langsung.',
    summaryEn:
      'Link your Google Drive account, then enable periodic schedules or sync your Documents folders right away.',
    tipId: 'Ketuk ikon jam untuk mengatur jadwal atau ketuk kartu akun untuk membuka Drive.',
    tipEn: 'Tap the clock icon to toggle schedules or tap the account card to open Drive.',
    simPreset: {
      driveConnected: true,
      allFilesGranted: true,
      isOffline: false,
    },
  },
  {
    id: 'drive-browse',
    featureId: 'browser-drive',
    titleId: 'Jelajahi & Cari Folder',
    titleEn: 'Browse & Search Folders',
    summaryId:
      'Telusuri folder Google Drive, saring item lewat pencarian, buat folder baru, atau unduh file ke ponsel.',
    summaryEn:
      'Browse your Google Drive folders, filter items with search, create folders, or download files to your phone.',
    tipId: 'Ketuk ikon unggah di kanan atas untuk memilih unggahan file atau folder.',
    tipEn: 'Tap the upload icon at the top right to upload files or folders.',
    simPreset: {
      showUploadMenu: false,
    },
  },
  {
    id: 'drive-mirror',
    featureId: 'folder-upload-dialog',
    titleId: 'Samakan Folder (Mirror)',
    titleEn: 'Mirror Device Folders',
    summaryId:
      'Pilih folder perangkat untuk diunggah dan aktifkan opsi Mirror agar isi folder Drive sama persis dengan ponsel Anda.',
    summaryEn:
      'Pick device folders to upload and turn on Mirror so your Drive folder stays an exact match with your phone.',
    tipId: 'Centang atau hapus centang opsi Mirror untuk melihat perubahan tombol aksi.',
    tipEn: 'Check or uncheck the Mirror box to see how the upload action adapts.',
  },
  {
    id: 'github-home',
    featureId: 'home-github',
    titleId: 'Akun & Repositori GitHub',
    titleEn: 'GitHub Accounts & Repos',
    summaryId:
      'Tambahkan token akses GitHub Anda, lipat atau buka daftar repositori, salin tautan web, dan unduh arsip ZIP.',
    summaryEn:
      'Add your GitHub access token, expand or collapse repository lists, copy web links, and download ZIP archives.',
    tipId: 'Ketuk tombol Tambah akun GitHub atau pilih salah satu repositori di daftar.',
    tipEn: 'Tap Add GitHub account or select any repository row from the list.',
  },
  {
    id: 'github-manage',
    featureId: 'browser-github-selection',
    titleId: 'Pilih Banyak, Pindah & Hapus',
    titleEn: 'Multi-Select, Move & Delete',
    summaryId:
      'Tekan lama file atau folder di GitHub untuk memilih beberapa item sekaligus, lalu ganti nama, pindahkan, atau hapus.',
    summaryEn:
      'Press and hold any file or folder in GitHub to select multiple items, then rename, move, or delete them together.',
    tipId: 'Ketuk item untuk menambah pilihan, atau ketuk tanda silang untuk kembali ke mode jelajah.',
    tipEn: 'Tap items to toggle selection, or tap the close icon to return to browse mode.',
    simPreset: {
      githubSelectionMode: true,
      showUploadMenu: false,
    },
  },
  {
    id: 'markdown-view',
    featureId: 'markdown-editor',
    titleId: 'Baca & Ubah Catatan Markdown',
    titleEn: 'Read & Edit Markdown Notes',
    summaryId:
      'Baca catatan rapi lengkap dengan daftar centang dan blok kode siap salin, atau ketuk ikon pensil untuk menyunting isi file.',
    summaryEn:
      'Read formatted notes with checklists and one-tap copyable code blocks, or tap the pencil icon to edit the file.',
    tipId: 'Ketuk ikon salin di pojok blok kode atau ketuk ikon pensil di kanan atas.',
    tipEn: 'Tap the copy icon on the code block or tap the pencil icon at the top right.',
    simPreset: {
      mdMode: 'read',
    },
  },
  {
    id: 'image-view',
    featureId: 'image-preview',
    titleId: 'Pratinjau Gambar & Unduh',
    titleEn: 'Image Preview & Download',
    summaryId:
      'Perbesar foto untuk melihat detail atau lihat gambar vektor dengan tajam, lalu unduh langsung ke folder Downloads.',
    summaryEn:
      'Zoom into photos or view crisp vector graphics, then save them directly to your phone Downloads folder.',
    tipId: 'Gunakan tombol perbesar atau ketuk ikon unduh di kanan atas.',
    tipEn: 'Use the zoom controls or tap the download icon at the top right.',
    simPreset: {
      imgMode: 'raster',
    },
  },
];
