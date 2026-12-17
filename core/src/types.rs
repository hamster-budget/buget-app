#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct LocalDate {
    pub year: i32,
    pub month: i32,
    pub day: i32,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Record)]
pub struct LocalDateTime {
    pub date: LocalDate,
    pub hour: i32,
    pub minute: i32,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum Category {
    Food,
    CafeSnack,
    ConvenienceMart,
    Shopping,
    Transport,
    Subscription,
    HousingTelecom,
    HobbyLeisure,
    Beauty,
    Health,
    Etc,
    Uncategorized,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum TxStatus {
    Normal,
    Cancelled,
    NeedsReview,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum TxSource {
    Card,
    Manual,
    Receipt,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum SourceKind {
    Sms,
    Messenger,
    CardApp,
}

#[derive(Clone, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum ReviewReason {
    AmountMissing,
    AmbiguousAmount,
    ForeignCurrency,
    CancelWithoutOriginal,
    FixedAmountMismatch,
    FixedAlreadyLinked,
    TransitBillingOverlap,
}
