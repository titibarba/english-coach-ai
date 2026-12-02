package com.englishcoachai.core.data

import com.englishcoachai.core.ai.AccessCodeStore

class FakeAccessCodeStore(private var code: String? = null) : AccessCodeStore {
    override fun get() = code
    override fun set(code: String?) { this.code = code }
}
