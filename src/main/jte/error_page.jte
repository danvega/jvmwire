@param int code
@param String headline
@param String description
@param String mastheadDate

@template.layout.page(
  title = code + " · " + headline + " | JVM Wire",
  activeNav = "",
  mastheadDate = mastheadDate,
  analytics = false,
  content = @`
    <section class="error-page" aria-labelledby="error-heading">
      <div class="error-copy">
        <div class="error-code">Error ${code}</div>
        <h1 id="error-heading">${headline}</h1>
        <p>${description}</p>
        <div class="error-links">
          <a class="action" href="/">&larr; Back to front page</a>
          <a href="#wire-search-input">Search stories</a>
        </div>
      </div>
      <svg class="error-art" aria-hidden="true" viewBox="0 0 360 276">
        <defs>
          <pattern id="screen-dots" width="6" height="6" patternUnits="userSpaceOnUse">
            <circle cx="3" cy="3" r="1" fill="currentColor" stroke="none"/>
          </pattern>
        </defs>
        <circle cx="177" cy="138" r="123" fill="var(--orbit)" stroke="none"/>
        <circle cx="177" cy="138" r="123" fill="url(#screen-dots)" stroke="none" opacity=".26"/>
        <ellipse cx="178" cy="240" rx="114" ry="9" fill="currentColor" stroke="none" opacity=".18"/>
        <path stroke="var(--ink)" d="M253 196h28q25 0 25 22t-24 22h-14q-15 0-15-11t15-12h40q29 0 29-29v-17" stroke-width="5"/>
        <g transform="rotate(15 337 170)">
          <path stroke="var(--ink)" d="M330 146v-12m13 12v-12"/>
          <path d="M323 146h27v9q0 14-14 14t-13-14z" fill="var(--case)"/>
          <path stroke="var(--ink)" d="M311 139l-5-6m27-13v-8m19 14 5-6"/>
        </g>
        <rect x="111" y="205" width="136" height="34" rx="5" fill="var(--shade)"/>
        <rect x="111" y="205" width="110" height="34" rx="5" fill="var(--case)"/>
        <rect x="86" y="43" width="186" height="179" rx="15" fill="var(--shade)"/>
        <rect x="86" y="43" width="158" height="179" rx="15" fill="var(--case)"/>
        <rect x="101" y="59" width="128" height="115" rx="12" fill="var(--shade)"/>
        <rect x="107" y="65" width="122" height="109" rx="9" fill="var(--glass)"/>
        <path d="M138 98l13 13m0-13-13 13m46-13 13 13m0-13-13 13M151 143h10v-7h13v7h10"
              stroke="var(--face)" stroke-width="5" stroke-linecap="square" stroke-linejoin="miter"/>
        <path d="M165 195h48" stroke-width="6"/>
        <rect x="105" y="190" width="11" height="11" rx="2" fill="var(--pop)"/>
        <path d="M254 74h8m-8 9h8m-8 9h8m-8 9h8"/>
        <path d="M58 52q0 21-20 21 20 0 20 21 0-21 20-21-20 0-20-21Zm230 58q0 13-12 13 12 0 12 13 0-13 12-13-12 0-12-13Z" fill="var(--spark)"/>
        <path stroke="var(--ink)" d="M43 172v18m-9-9h18M264 11v16m-8-8h16"/>
      </svg>
    </section>
  `
)
