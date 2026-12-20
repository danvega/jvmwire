@param String mastheadDate
@param String token
@param boolean configured
@param boolean failed

@template.layout.page(
  title = "Admin sign in | JVM Wire",
  activeNav = "sources",
  mastheadDate = mastheadDate,
  analytics = false,
  content = @`
    <section class="admin-login">
      <a class="eyebrow" href="/sources">&larr; Sources</a>
      <h1>Admin sign in</h1>
      @if(configured)
        <p>Sign in to manage sources and refresh feeds.</p>
        @if(failed)
          <p class="form-error" role="alert">Sign-in failed. Check your password and try again.</p>
        @endif
        <form action="/admin/login" method="post" class="admin-form">
          <input type="hidden" name="_csrf" value="${token}">
          <input type="hidden" name="username" value="admin" autocomplete="username">
          <label>Admin password
            <input type="password" name="password" autocomplete="current-password" required>
          </label>
          <button type="submit" class="action">Sign in &rarr;</button>
        </form>
      @else
        <p>Admin access is disabled. Set <code>JVMWIRE_ADMIN_PASSWORD</code> and restart JVM Wire to enable it.</p>
      @endif
    </section>
  `
)
