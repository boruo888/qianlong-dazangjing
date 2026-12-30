<?php
/** 404 */
require __DIR__ . '/inc/layout.php';
http_response_code(404);
render_header(['title' => '页面未找到', 'robots' => 'noindex,follow', 'canonical' => '']);
?>
<div class="empty-state">
  <p class="empty-ico">☸</p>
  <h1>这一页不在藏中</h1>
  <p>页面可能已移动，或者链接有误。</p>
  <p style="margin-top:18px"><a class="btn primary" href="/">回到首页</a></p>
</div>
<?php render_footer(); ?>