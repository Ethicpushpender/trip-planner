// Option lists for selects and chips. Values match the backend enums.
export const TRIP_TYPES = ['SPIRITUAL_TOUR', 'FAMILY_TRIP', 'FRIENDS_GROUP_TRIP', 'CORPORATE_RETREAT', 'ADVENTURE_TRIP', 'EDUCATIONAL_TRIP', 'RELIGIOUS_EVENT', 'CUSTOM_EVENT']
export const BUDGET_TIERS = ['BUDGET', 'STANDARD', 'PREMIUM']
export const TRANSPORT_MODES = ['BUS', 'TRAIN', 'FLIGHT', 'PRIVATE_CAR', 'TEMPO_TRAVELLER', 'SELF_DRIVE']
export const ACCOMMODATION_TYPES = ['NONE', 'BUDGET_HOTEL', 'STANDARD_HOTEL', 'PREMIUM_HOTEL', 'ASHRAM_DHARAMSHALA', 'RESORT']
export const FOOD_PREFERENCES = ['VEGETARIAN', 'VEGAN', 'JAIN', 'GENERAL']
export const PACES = ['RELAXED', 'MODERATE', 'PACKED']
export const SPECIAL_REQUIREMENTS = ['ELDERLY_FRIENDLY', 'CHILD_FRIENDLY', 'WHEELCHAIR_ACCESSIBLE', 'SPIRITUAL_ACTIVITIES', 'ADVENTURE_ACTIVITIES']
export const STATUSES = ['DRAFT', 'PLANNED', 'CONFIRMED', 'COMPLETED', 'CANCELLED']
export const TRIP_EXPENSE_CATEGORIES = ['TRANSPORTATION', 'ACCOMMODATION', 'FOOD', 'LOCAL_TRANSPORT', 'ACTIVITIES', 'GUIDE', 'MISCELLANEOUS']
export const EVENT_EXPENSE_CATEGORIES = ['VENUE', 'FOOD', 'DECORATION', 'SOUND_SYSTEM', 'PHOTOGRAPHY', 'TRANSPORTATION', 'GUEST_MANAGEMENT', 'MISCELLANEOUS']
export const COST_BASES = ['FIXED', 'PER_PERSON', 'PER_DAY', 'PER_PERSON_PER_DAY']
export const COST_STATUSES = ['ESTIMATE', 'QUOTED', 'CONFIRMED']
export const AGE_GROUPS = ['ADULT', 'CHILD', 'SENIOR']
export const PAYMENT_STATUSES = ['PENDING', 'ADVANCE_PAID', 'PARTIALLY_PAID', 'FULLY_PAID', 'REFUNDED']
export const EVENT_TYPES = ['SPIRITUAL_GATHERING', 'CORPORATE_EVENT', 'SEMINAR', 'FAMILY_CELEBRATION', 'RELIGIOUS_FESTIVAL', 'RETREAT', 'COMMUNITY_PROGRAM']
export const INVITATION_STYLES = [
  { value: 'SHORT', label: 'Short WhatsApp invitation' },
  { value: 'DETAILED', label: 'Detailed professional invitation' },
  { value: 'PROMOTIONAL', label: 'Attractive promotional invitation' },
]
export const LANGUAGES = [
  { value: 'ENGLISH', label: 'English' },
  { value: 'HINDI', label: 'Hindi' },
  { value: 'HINGLISH', label: 'Hinglish' },
]
export const ACTIVITY_TYPES = ['TRAVEL', 'VISIT', 'MEAL', 'REST', 'CHECK_IN', 'CHECK_OUT', 'ACTIVITY', 'OTHER']
export const TIMES_OF_DAY = ['MORNING', 'AFTERNOON', 'EVENING']
export const PACKING_CATEGORIES = ['Essential Items', 'Clothing', 'Spiritual Trip', 'Group Travel', 'Special Requirements']
export const SPIRITUAL_TYPES = ['SPIRITUAL_TOUR', 'RELIGIOUS_EVENT', 'SPIRITUAL_GATHERING', 'RELIGIOUS_FESTIVAL']

/** Chart colours per expense category, readable in both themes. */
export const CATEGORY_COLORS: Record<string, string> = {
  TRANSPORTATION: '#1f7a8c', ACCOMMODATION: '#f2a007', FOOD: '#2f7d4f', LOCAL_TRANSPORT: '#7a5ea8', ACTIVITIES: '#d2603a',
  GUIDE: '#4a90c2', MISCELLANEOUS: '#8a979a', VENUE: '#1f7a8c', DECORATION: '#c2569a', SOUND_SYSTEM: '#7a5ea8',
  PHOTOGRAPHY: '#4a90c2', GUEST_MANAGEMENT: '#d2603a',
}
