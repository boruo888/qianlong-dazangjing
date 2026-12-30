<?php
/**
 * 配置文件示例
 *
 * 用法：复制本文件为 config.local.php，填入自己的配置。
 * config.local.php 含敏感信息，已被 .gitignore 排除，请勿提交。
 */
return [
    // MySQL 数据库
    'db_host' => 'localhost',
    'db_name' => 'qld',
    'db_user' => 'qld',
    'db_pass' => '',

    // AI 解读（可选）：OpenAI 兼容的 /chat/completions 接口
    // 留空 ai_api_key 时仅「AI 解读」不可用，其余功能不受影响
    'ai_api_base' => 'https://api.deepseek.com/v1',
    'ai_api_key'  => '',
    'ai_model'    => 'deepseek-chat',
];