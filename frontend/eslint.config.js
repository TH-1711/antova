import reactHooks from 'eslint-plugin-react-hooks';
import tseslint from 'typescript-eslint';

// Luật kiến trúc của frontend, vai trò giống ArchUnit bên backend.
// Lỗi ở đây nghĩa là mã đặt sai chỗ: chuyển mã, đừng tắt luật.
const forbid = (...patterns) => ({
  'no-restricted-imports': ['error', { patterns }],
});
const noDeepRelative = { group: ['../*'], message: 'Dùng đường dẫn @/ thay cho ../' };

// Golden ref không có bóng đổ, gradient, bo góc lớn hay cỡ chữ tự đặt.
const OFF_GOLDEN = String.raw`(^|[\s:])(shadow(?!-panel)(-|\s|$)|bg-(gradient|linear)-|rounded(-[trblse]{1,2})?-(lg|xl|2xl|3xl|\[)|text-\[|font-\[)`;
const OFF_GOLDEN_MESSAGE = 'Ngoài golden/frontend.md: bóng đổ, gradient, bo góc lớn hoặc cỡ chữ tự đặt.';

export default tseslint.config(
  { ignores: ['dist', 'node_modules'] },
  ...tseslint.configs.recommended,
  reactHooks.configs.flat.recommended,
  {
    files: ['src/**/*.{ts,tsx}'],
    rules: {
      ...forbid(noDeepRelative),
      'no-restricted-syntax': [
        'error',
        {
          selector: "JSXAttribute[name.name='className'] Literal[value=/\\[#|(bg|text|border)-(red|blue|green|gray|slate|zinc|yellow|purple|indigo)-\\d/]",
          message: 'Dùng token màu trong src/styles/tokens.css, không dùng mã màu hay bảng màu mặc định.',
        },
        {
          selector: `JSXAttribute[name.name='className'] Literal[value=/${OFF_GOLDEN}/]`,
          message: OFF_GOLDEN_MESSAGE,
        },
        {
          selector: `JSXAttribute[name.name='className'] TemplateElement[value.raw=/${OFF_GOLDEN}/]`,
          message: OFF_GOLDEN_MESSAGE,
        },
        {
          selector: "JSXAttribute[name.name='style']",
          message: 'Dùng class Tailwind, không dùng style nội tuyến.',
        },
      ],
      'no-restricted-globals': ['error', { name: 'fetch', message: 'Gọi API qua @/lib/api.' }],
    },
  },
  {
    files: ['src/screens/**/*.{ts,tsx}'],
    rules: {
      ...forbid(noDeepRelative, {
        group: ['@/screens/*', '@/app/*'],
        message: 'Screen không import screen khác. Phần dùng chung chuyển vào @/components hoặc @/lib.',
      }),
    },
  },
  {
    files: ['src/components/**/*.{ts,tsx}'],
    rules: {
      ...forbid(noDeepRelative, {
        group: ['@/screens/*', '@/app/*', '@/lib/api', '@/lib/session'],
        message: 'Component chỉ nhận props, không biết về screen, API hay phiên đăng nhập.',
      }),
    },
  },
  {
    files: ['src/lib/**/*.{ts,tsx}'],
    rules: {
      ...forbid(noDeepRelative, {
        group: ['@/screens/*', '@/components/*', '@/app/*'],
        message: 'lib là lớp dưới cùng, không import giao diện.',
      }),
    },
  },
  { files: ['src/lib/api.ts'], rules: { 'no-restricted-globals': 'off' } },
);
