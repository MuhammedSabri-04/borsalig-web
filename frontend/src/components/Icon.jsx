// P-11.2 – Tasarımdaki çizgi simgeler. Rengi bulunduğu yerin yazı rengidir.
const SHAPES = {
  home: <path d="M4 11l8-7 8 7v9h-5v-6H9v6H4z" />,
  menu: <path d="M4 7h16M4 12h16M4 17h16" />,
  markets: <path d="M4 17l5-6 4 3 7-8M15 6h5v5" />,
  portfolio: <path d="M4 8h16v11H4zM9 8V5h6v3M4 13h16" />,
  orders: <path d="M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01" />,
  leagues: <path d="M9 20V6h6v14M3 20v-8h6M15 10h6v10M2 20h20" />,
  users: (
    <>
      <circle cx="9" cy="8" r="3.6" />
      <path d="M2.5 20c0-4.2 3.2-6 6.5-6s6.5 1.8 6.5 6M15.5 4.6a3.6 3.6 0 0 1 0 6.8M18 14.6c2.2.8 3.5 2.6 3.5 5.4" />
    </>
  ),
  roles: (
    <>
      <circle cx="8" cy="15" r="4" />
      <path d="M11 12l8-8M16 7l3 3" />
    </>
  ),
  marketAdmin: (
    <>
      <circle cx="15" cy="7" r="2.5" />
      <circle cx="9" cy="17" r="2.5" />
      <path d="M4 7h8.5M17.5 7H20M4 17h2.5M11.5 17H20" />
    </>
  ),
  reports: <path d="M5 20v-9M12 20V4M19 20v-6" />,
  eye: (
    <>
      <path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z" />
      <circle cx="12" cy="12" r="2.8" />
    </>
  ),
  alarm: (
    <>
      <circle cx="12" cy="13" r="7.5" />
      <path d="M12 9v4l2.8 2M3 6l3-3M21 6l-3-3" />
    </>
  ),
  bell: (
    <>
      <path d="M6 10a6 6 0 0 1 12 0c0 5 2 6 2 7H4c0-1 2-2 2-7z" />
      <path d="M10 20.5a2.2 2.2 0 0 0 4 0" />
    </>
  ),
  trophy: (
    <>
      <path d="M7 4h10v6a5 5 0 0 1-10 0z" />
      <path d="M7 6H4c0 3 1 4 3 4M17 6h3c0 3-1 4-3 4M12 15v4M8 20h8" />
    </>
  ),
  profile: (
    <>
      <circle cx="12" cy="8" r="4" />
      <path d="M4 21c0-5 4-7 8-7s8 2 8 7" />
    </>
  ),
  search: (
    <>
      <circle cx="11" cy="11" r="6.5" />
      <path d="M16 16l5 5" />
    </>
  ),
  back: <path d="M19 12H5M11 6l-6 6 6 6" />,
  copy: <path d="M9 9h11v11H9zM5 15H4V4h11v1" />,
  check: <path d="M5 12.5l4.5 4.5L19 7" />,
  chevronDown: <path d="M5 9l7 7 7-7" />,
  minus: <path d="M5 12h14" />,
  plus: <path d="M12 5v14M5 12h14" />,
  eyeOff: (
    <>
      <path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z" />
      <circle cx="12" cy="12" r="2.8" />
      <path d="M4 4l16 16" />
    </>
  ),
  warning: (
    <>
      <path d="M12 4l9 16H3z" />
      <path d="M12 10v4M12 17v.01" />
    </>
  ),
};

export default function Icon({ name, size = 24 }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      {SHAPES[name]}
    </svg>
  );
}
