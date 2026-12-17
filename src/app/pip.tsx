export default function Pip({ listening = false }: { listening?: boolean }) {
  return (
    <svg
      className={listening ? "pip listening" : "pip"}
      viewBox="0 0 440 352"
      fill="none"
      aria-hidden="true"
    >
      <defs>
        <linearGradient id="feather" x1=".32" x2=".72" y1="0" y2="1">
          <stop stopColor="#37394A" />
          <stop offset=".6" stopColor="#181927" />
          <stop offset="1" stopColor="#252436" />
        </linearGradient>
        <linearGradient id="belly" x2=".1" y2="1">
          <stop stopColor="#fffef9" />
          <stop offset="1" stopColor="#fff3d9" />
        </linearGradient>
        <linearGradient id="ear" x2=".25" y2="1">
          <stop stopColor="#ff9779" />
          <stop offset="1" stopColor="#ea502d" />
        </linearGradient>
      </defs>
      <circle cx="243" cy="268" r="205" fill="#f4af1d" opacity=".42" />
      <g
        stroke="#262335"
        strokeWidth="5"
        strokeLinecap="round"
        className="rays"
      >
        <path d="M72 92 47 76m41-5L78 46m-19 70-27-4" />
        <path d="M365 123l20-23m-6 42 27-9" />
      </g>
      <path
        d="M44 178q-1 19-18 21 16 1 18 21 2-19 18-21-16-3-18-21M352 35q-1 15-16 18 15 1 16 17 1-16 16-17-15-3-16-18"
        fill="#fffbe1"
      />
      <path
        d="M106 349Q81 262 131 193Q254 145 316 219Q360 249 358 360Z"
        fill="url(#feather)"
      />
      <g className="head">
        <path
          d="M95 157Q77 96 121 59Q162 22 228 24Q313 22 344 82Q357 108 348 171"
          stroke="#191827"
          strokeWidth="21"
        />
        <path
          d="M89 122C84 14 299-19 340 89"
          stroke="#5d5860"
          strokeWidth="5"
          strokeLinecap="round"
        />
        <g transform="rotate(-10 95 151)">
          <rect x="66" y="113" width="61" height="93" rx="28" fill="#1c1928" />
          <rect
            x="64"
            y="120"
            width="40"
            height="75"
            rx="18"
            fill="url(#ear)"
          />
        </g>
        <path
          d="M97 206Q94 135 120 91Q150 45 205 48Q187 37 178 39Q195 22 217 44Q218 26 240 26Q229 36 231 45C326 49 351 129 337 222L319 267L105 262Z"
          fill="url(#feather)"
        />
        <path
          d="M117 203C101 149 132 93 175 104Q196 108 209 137C223 92 278 78 302 133Q325 173 302 212C282 248 260 241 291 280Q316 314 315 355H110Q98 294 135 245Q121 225 117 203"
          fill="url(#belly)"
        />
        <g className="eyes" fill="#1c1928">
          <ellipse cx="157" cy="169" rx="14" ry="22" />
          <ellipse cx="251" cy="166" rx="15" ry="23" />
          <g fill="white">
            <circle cx="152" cy="160" r="5" />
            <circle cx="245" cy="157" r="5" />
          </g>
        </g>
        <g fill="#ff9981" opacity=".66">
          <ellipse cx="137" cy="201" rx="15" ry="8" />
          <ellipse cx="277" cy="196" rx="17" ry="8" />
        </g>
        <path d="M178 192Q198 169 222 190Q206 224 185 206Z" fill="#e36720" />
        <path
          d="M174 192Q194 162 224 187Q231 194 221 197Q203 205 178 199Q170 197 174 192"
          fill="#ffad13"
        />
        <path
          d="M187 186Q194 181 202 183"
          stroke="#ffe177"
          strokeWidth="4"
          strokeLinecap="round"
        />
        <path
          d="M320 128Q315 63 262 46"
          stroke="#161727"
          strokeWidth="14"
          strokeLinecap="round"
        />
        <g transform="rotate(9 334 154)">
          <rect
            x="296"
            y="106"
            width="64"
            height="103"
            rx="29"
            fill="#201c2b"
          />
          <rect
            x="310"
            y="108"
            width="56"
            height="96"
            rx="27"
            fill="url(#ear)"
          />
          <rect x="330" y="116" width="37" height="78" rx="18" fill="#ff7452" />
          <path
            d="M320 139q0-20 17-23"
            stroke="#ffc29d"
            strokeWidth="5"
            strokeLinecap="round"
          />
          <path
            d="M340 157v6m7-16v22m7-18v13"
            stroke="#622e30"
            strokeWidth="4"
            strokeLinecap="round"
          />
        </g>
        <path
          d="M345 177Q352 232 251 233"
          stroke="#171825"
          strokeWidth="7"
          strokeLinecap="round"
        />
        <rect
          x="223"
          y="221"
          width="47"
          height="23"
          rx="11"
          transform="rotate(-6 246 232)"
          fill="#1d1c2a"
        />
        <path
          d="M231 227h15"
          stroke="#515366"
          strokeWidth="4"
          strokeLinecap="round"
        />
      </g>
      <g transform="rotate(-10 196 324)">
        <rect x="108" y="271" width="170" height="125" rx="14" fill="#423965" />
        <rect x="113" y="272" width="166" height="117" rx="12" fill="#8d79e7" />
        <rect x="127" y="284" width="138" height="108" rx="4" fill="#fffdf7" />
        <rect x="163" y="265" width="68" height="22" rx="7" fill="#373544" />
        <path
          d="M156 307h85m-85 14h51m-51 16h76"
          stroke="#c4bbb0"
          strokeWidth="5"
          strokeLinecap="round"
        />
        <path
          d="m135 306 5 6 9-12m-14 23 5 6 9-12"
          stroke="#219773"
          strokeWidth="4"
          strokeLinejoin="round"
        />
      </g>
      <path
        d="M97 255Q64 296 81 341Q90 368 130 354Q161 342 167 318Q171 292 134 299L106 304"
        fill="url(#feather)"
      />
      <g className="wing">
        <path
          d="M303 270Q344 265 350 312Q344 355 305 358Q255 363 231 327Q223 306 251 303L281 306"
          fill="url(#feather)"
        />
        <path d="M224 319 318 253l10 14-95 64-23 5Z" fill="#ff7746" />
        <path d="m224 319 9 12-23 5Z" fill="#ffe7b0" />
        <path d="M210 336l11-8 3 5Z" fill="#242336" />
        <path d="m302 264 8 13" stroke="#eee6dc" strokeWidth="9" />
        <path
          d="M299 308Q273 293 247 304Q242 316 261 322L287 326"
          fill="#242435"
        />
      </g>
    </svg>
  );
}
