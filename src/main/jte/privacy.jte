@param String activeNav
@param String mastheadDate

@template.layout.page(
  share = dev.jvmwire.web.SocialCard.section("/privacy"),
  title = "Privacy | JVM Wire",
  activeNav = activeNav,
  mastheadDate = mastheadDate,
  content = @`
    <header class="intro">
      <div>
        <div class="eyebrow">Privacy</div>
        <h1>What JVM Wire collects</h1>
        <p>JVM Wire uses Google Analytics to count visits. That is the only tracking on the site. The numbers are for me, Dan Vega, to see what people read and make the site better. I don't use them for anything else.</p>
      </div>
    </header>

    <article class="privacy">
      <section>
        <h2>What is collected</h2>
        <ul>
          <li>The pages you view and the site or search engine that sent you here.</li>
          <li>Searches you run on JVM Wire.</li>
          <li>Links you follow to other sites, so I can see which sources people read.</li>
          <li>General device details, like browser, operating system and screen size.</li>
          <li>Approximate location, such as country and city. Google Analytics does not log or store IP addresses.</li>
          <li>A few site actions: changing the theme, switching dark mode and copying the MCP endpoint.</li>
        </ul>
      </section>

      <section>
        <h2>What I don't do</h2>
        <ul>
          <li>No ads. Ad personalization and Google signals are turned off.</li>
          <li>I don't sell, share or rent the data.</li>
          <li>I don't use it for marketing or to build profiles of anyone.</li>
          <li>JVM Wire has no accounts or sign-ups. It doesn't ask for your name or email.</li>
        </ul>
      </section>

      <section>
        <h2>Source suggestions</h2>
        <p>When you suggest a source, JVM Wire saves the publication name, website and optional feed URL for editorial review. When email alerts are enabled, Resend delivers these details to the editor. Please submit only public URLs.</p>
      </section>

      <section>
        <h2>Cookies and storage</h2>
        <p>Google Analytics sets two first-party cookies, <code>_ga</code> and <code>_ga_&lt;ID&gt;</code>. They tell one visit from another and expire after two years at most. JVM Wire also saves your theme choice in your browser's local storage. That setting never leaves your device.</p>
      </section>

      <section>
        <h2>How long data is kept</h2>
        <p>Google Analytics keeps visit data for 14 months. After that it is deleted.</p>
      </section>

      <section>
        <h2>Feeds, the API and agents</h2>
        <p>The RSS and Atom feeds, the JSON API and the MCP server don't run Google Analytics. The hosting provider keeps standard server logs, like any website.</p>
      </section>

      <section>
        <h2>Opting out</h2>
        <p>Any content blocker will stop Google Analytics. You can also install the <a href="https://tools.google.com/dlpage/gaoptout" target="_blank" rel="noopener noreferrer">Google Analytics opt-out add-on</a>. The site works the same either way.</p>
      </section>

      <section>
        <h2>Questions</h2>
        <p>Reach me through <a href="https://www.danvega.dev" target="_blank" rel="noopener noreferrer">danvega.dev</a>.</p>
        <p class="updated">Last updated December 26, 2026.</p>
      </section>
    </article>
  `
)
