package com.debtledger.app.data.repository

import androidx.annotation.StringRes

class ValidationException(@StringRes val messageRes: Int) : Exception()
